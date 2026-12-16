package com.mokatest.platform.demos.accesslog;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.APPEND;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

/** 每个目录、前缀只允许一个写入者；由外层调度维护和关闭。 */
final class RollingLogFiles implements AutoCloseable {
    private record Part(Path path, LocalDate date, long index, boolean gzip) {}

    private final Path directory;
    private final String prefix;
    private final long maxFileBytes;
    private final Clock clock;
    private final Pattern names;
    private FileChannel output;
    private Path activePath;
    private LocalDate day;
    private long nextIndex;
    private boolean closed;

    RollingLogFiles(Path directory, String prefix, long maxFileBytes, Clock clock) {
        if (!prefix.matches("[a-zA-Z0-9_-]+") || maxFileBytes <= 0) {
            throw new IllegalArgumentException("Invalid log prefix or size limit");
        }
        this.directory = Objects.requireNonNull(directory).toAbsolutePath().normalize();
        this.prefix = prefix;
        this.maxFileBytes = maxFileBytes;
        this.clock = Objects.requireNonNull(clock);
        this.names = Pattern.compile(Pattern.quote(prefix)
                + "-(\\d{4}-\\d{2}-\\d{2})\\.(0|[1-9]\\d*)\\.log(\\.gz)?");
    }

    synchronized void append(byte[] record) throws IOException {
        if (closed) throw new IOException("Log writer closed");
        if (record.length > maxFileBytes) throw new IOException("Log record exceeds file limit");
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(day) || (output != null && output.size() > maxFileBytes - record.length)) {
            roll(today, record.length);
        }
        if (output == null) {
            Path path = directory.resolve(prefix + "-" + day + "." + nextIndex + ".log");
            if (Files.exists(archivePath(path), NOFOLLOW_LINKS)) throw new IOException("Archive already exists");
            output = FileChannel.open(path, CREATE_NEW, WRITE, NOFOLLOW_LINKS);
            activePath = path;
            nextIndex++;
        }
        ByteBuffer bytes = ByteBuffer.wrap(record);
        while (bytes.hasRemaining()) output.write(bytes);
        if (output.size() == maxFileBytes) roll(today, 0);
    }

    synchronized void maintain() throws IOException {
        if (closed) throw new IOException("Log writer closed");
        roll(LocalDate.now(clock), 0);
    }

    // 只在首次打开、滚动和定时维护时扫描目录；同时处理关机期间跨日的明文文件。
    private void roll(LocalDate today, int required) throws IOException {
        if (output != null) output.close();
        output = null;
        activePath = null;
        long next = today.equals(day) ? nextIndex : 0;
        day = null; // 任一步失败，下一次 append 重新检查磁盘状态
        Files.createDirectories(directory);
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) throw new IOException("Invalid log directory");
        List<Part> parts = scan();
        for (Part part : parts) {
            if (part.date.equals(today)) next = Math.max(next, part.index + 1);
        }
        Path resume = null;
        LocalDate oldest = today.minusDays(14);
        for (Part part : parts) {
            Path path = part.path;
            if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) continue;
            if (part.date.isBefore(oldest)) {
                Files.delete(path);
            } else if (!part.gzip && !Files.exists(archivePath(path), NOFOLLOW_LINKS)) {
                // 已有同号归档时不覆盖、不续写，也不假设两份内容相同。
                if (part.date.equals(today) && part.index == next - 1
                        && Files.size(path) <= maxFileBytes - Math.max(required, 1)) {
                    resume = path;
                } else {
                    compress(path);
                }
            }
        }
        if (resume != null) {
            output = FileChannel.open(resume, APPEND, NOFOLLOW_LINKS);
            activePath = resume;
        }
        day = today;
        nextIndex = next;
    }

    record StoredLog(Path path, LocalDate date, long index, FileTime modified, long bytes, boolean active) {}

    synchronized List<StoredLog> storedLogs() throws IOException {
        List<StoredLog> logs = new ArrayList<>();
        if (!Files.exists(directory, NOFOLLOW_LINKS)) return logs;
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) throw new IOException("Invalid log directory");
        for (Part part : scan()) {
            var attrs = Files.readAttributes(part.path, BasicFileAttributes.class, NOFOLLOW_LINKS);
            if (attrs.isRegularFile()) {
                logs.add(new StoredLog(part.path, part.date, part.index, attrs.lastModifiedTime(),
                        attrs.size(), part.path.equals(activePath)));
            }
        }
        return logs;
    }

    synchronized boolean deleteInactive(StoredLog log) throws IOException {
        Path path = log.path();
        if (!directory.equals(path.getParent()) || !names.matcher(path.getFileName().toString()).matches()
                || path.equals(activePath) || !Files.isDirectory(directory, NOFOLLOW_LINKS)
                || !Files.isRegularFile(path, NOFOLLOW_LINKS)) return false;
        return Files.deleteIfExists(path);
    }

    private List<Part> scan() throws IOException {
        List<Part> parts = new ArrayList<>();
        try (var entries = Files.newDirectoryStream(directory)) {
            for (Path path : entries) {
                var match = names.matcher(path.getFileName().toString());
                if (!match.matches()) continue;
                try {
                    long index = Long.parseLong(match.group(2));
                    if (index < Long.MAX_VALUE) {
                        parts.add(new Part(path, LocalDate.parse(match.group(1)), index, match.group(3) != null));
                    }
                } catch (DateTimeParseException | NumberFormatException ignored) {
                    // 非法日期或序号不属于本写入器。
                }
            }
        }
        parts.sort(Comparator.comparing(Part::date).thenComparingLong(Part::index));
        return parts;
    }

    private static Path archivePath(Path path) {
        return path.resolveSibling(path.getFileName() + ".gz");
    }

    private void compress(Path source) throws IOException {
        FileTime modified = Files.getLastModifiedTime(source, NOFOLLOW_LINKS);
        Path target = archivePath(source);
        Path temp = Files.createTempFile(directory, prefix + "-", ".tmp");
        try {
            try (var in = Files.newInputStream(source, NOFOLLOW_LINKS);
                 var out = Files.newOutputStream(temp, WRITE, NOFOLLOW_LINKS);
                 var gzip = new GZIPOutputStream(out, 8192)) {
                in.transferTo(gzip);
            }
            // 临时文件默认 0600 会屏蔽目录继承的只读 ACL。压缩成功后才恢复读掩码，
            // 不向组开放写权限，也不扩大仅所有者可读的源文件权限。
            var view = Files.getFileAttributeView(temp, PosixFileAttributeView.class, NOFOLLOW_LINKS);
            if (view != null && Files.getPosixFilePermissions(source, NOFOLLOW_LINKS)
                    .contains(PosixFilePermission.GROUP_READ)) {
                view.setPermissions(java.util.EnumSet.of(PosixFilePermission.OWNER_READ,
                        PosixFilePermission.OWNER_WRITE, PosixFilePermission.GROUP_READ));
            }
            Files.setLastModifiedTime(temp, modified);
            Files.move(temp, target); // 同目录发布，不使用 REPLACE_EXISTING
            Files.delete(source);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public synchronized void close() throws IOException {
        closed = true;
        if (output != null) output.close(); // 当天未满的文件保留原样，重启后续写
    }
}
