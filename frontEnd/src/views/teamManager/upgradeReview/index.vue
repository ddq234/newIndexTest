<template>
  <div class="upgrade-review-page">
    <div class="page-header">
      <div class="header-left">
        <h2 class="page-title">升级审批</h2>
        <p class="page-subtitle">
          个人团队申请升级为正式团队，审批通过后才会真正升级；团队仍可正常使用个人空间。
        </p>
      </div>
      <a-space>
        <a-radio-group v-model="statusFilter" type="button" size="small" @change="loadList">
          <a-radio value="0">待审批</a-radio>
          <a-radio value="1">已通过</a-radio>
          <a-radio value="2">已驳回</a-radio>
          <a-radio value="all">全部</a-radio>
        </a-radio-group>
        <a-button size="small" :loading="loading" @click="loadList">
          <template #icon><icon-refresh /></template>
          刷新
        </a-button>
      </a-space>
    </div>

    <a-card :bordered="false" class="review-card">
      <a-table
        :data="requestList"
        :loading="loading"
        :pagination="{ pageSize: 10, showTotal: true }"
        row-key="id"
        stripe
      >
        <template #columns>
          <a-table-column title="团队" data-index="currentTeamName" :width="180">
            <template #cell="{ record }">
              <span v-if="record.currentTeamName">{{ record.currentTeamName }}</span>
              <a-tag v-else size="small" color="gray">团队已删除</a-tag>
            </template>
          </a-table-column>
          <a-table-column title="申请名称" data-index="teamName" :width="160" />
          <a-table-column title="申请人" data-index="applicantName" :width="120" />
          <a-table-column title="申请时间" :width="150">
            <template #cell="{ record }">{{ formatDate(record.createdAt) }}</template>
          </a-table-column>
          <a-table-column title="状态" :width="100">
            <template #cell="{ record }">
              <a-tag size="small" :color="statusMeta(record.status).color">
                {{ statusMeta(record.status).text }}
              </a-tag>
            </template>
          </a-table-column>
          <a-table-column title="审批信息" :width="200">
            <template #cell="{ record }">
              <div v-if="record.status !== 0" class="review-info">
                <span>{{ record.reviewerName || '-' }}</span>
                <span class="review-time">{{ formatDate(record.reviewedAt) }}</span>
              </div>
              <span v-else class="muted">-</span>
            </template>
          </a-table-column>
          <a-table-column title="驳回原因" :width="200">
            <template #cell="{ record }">
              <a-tooltip v-if="record.reviewRemark" :content="record.reviewRemark">
                <span class="ellipsis">{{ record.reviewRemark }}</span>
              </a-tooltip>
              <span v-else class="muted">-</span>
            </template>
          </a-table-column>
          <a-table-column title="操作" :width="150" fixed="right">
            <template #cell="{ record }">
              <a-space v-if="record.status === 0">
                <a-button type="text" size="small" @click="handleApprove(record)">
                  通过
                </a-button>
                <a-button type="text" size="small" status="danger" @click="openReject(record)">
                  驳回
                </a-button>
              </a-space>
              <span v-else class="muted">已处理</span>
            </template>
          </a-table-column>
        </template>
        <template #empty>
          <a-empty description="暂无升级申请" />
        </template>
      </a-table>
    </a-card>

    <!-- 驳回弹窗 -->
    <a-modal
      v-model:visible="rejectVisible"
      title="驳回升级申请"
      :mask-closable="false"
      :ok-loading="rejecting"
      ok-text="确认驳回"
      cancel-text="取消"
      @before-ok="handleReject"
    >
      <p class="reject-tip">
        驳回团队「{{ rejectTarget?.currentTeamName || rejectTarget?.teamName }}」的升级申请，
        原因会展示给申请人。
      </p>
      <a-textarea
        v-model="rejectRemark"
        placeholder="请填写驳回原因（必填）"
        :max-length="255"
        show-word-limit
        :auto-size="{ minRows: 3, maxRows: 5 }"
      />
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import dayjs from 'dayjs';
import { Message, Modal } from '@arco-design/web-vue';
import {
  approveUpgradeRequest,
  getUpgradeRequestList,
  rejectUpgradeRequest,
} from '@/api/MyApi/team';

interface UpgradeRequestItem {
  id: number;
  teamId: number;
  currentTeamName?: string;
  teamName: string;
  description?: string;
  applicantId: number;
  applicantName?: string;
  status: number;
  reviewerName?: string;
  reviewRemark?: string;
  reviewedAt?: string;
  createdAt?: string;
}

const loading = ref(false);
const statusFilter = ref('0');
const requestList = ref<UpgradeRequestItem[]>([]);

const rejectVisible = ref(false);
const rejecting = ref(false);
const rejectRemark = ref('');
const rejectTarget = ref<UpgradeRequestItem | null>(null);

const formatDate = (date?: string) => (date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-');

const statusMeta = (status: number) => {
  if (status === 0) return { text: '待审批', color: 'orange' };
  if (status === 1) return { text: '已通过', color: 'green' };
  return { text: '已驳回', color: 'red' };
};

const loadList = async () => {
  loading.value = true;
  try {
    const status = statusFilter.value === 'all' ? undefined : Number(statusFilter.value);
    const res: any = await getUpgradeRequestList(status);
    if (res.code === 200) {
      requestList.value = res.data || [];
    } else {
      requestList.value = [];
      Message.error(res.msg || '加载升级申请失败');
    }
  } catch (e) {
    console.error(e);
    requestList.value = [];
    Message.error('加载升级申请失败');
  } finally {
    loading.value = false;
  }
};

const handleApprove = (record: UpgradeRequestItem) => {
  Modal.confirm({
    title: '通过升级申请',
    content: `确认将团队「${record.currentTeamName || record.teamName}」升级为正式团队「${record.teamName}」吗？通过后团队将支持邀请成员和多个项目。`,
    okText: '通过',
    cancelText: '取消',
    onOk: async () => {
      try {
        const res: any = await approveUpgradeRequest({ id: record.id, teamId: record.teamId });
        if (res.code === 200) {
          Message.success(res.msg || '已通过升级申请');
          await loadList();
        } else {
          Message.error(res.msg || '审批失败');
        }
      } catch (e) {
        console.error(e);
        Message.error('审批失败');
      }
    },
  });
};

const openReject = (record: UpgradeRequestItem) => {
  rejectTarget.value = record;
  rejectRemark.value = '';
  rejectVisible.value = true;
};

const handleReject = async (done: (closed: boolean) => void) => {
  const remark = rejectRemark.value.trim();
  if (!remark) {
    Message.warning('请填写驳回原因');
    done(false);
    return;
  }
  if (!rejectTarget.value?.id) {
    done(false);
    return;
  }
  rejecting.value = true;
  try {
    const res: any = await rejectUpgradeRequest({
      id: rejectTarget.value.id,
      teamId: rejectTarget.value.teamId,
      remark,
    });
    if (res.code === 200) {
      Message.success(res.msg || '已驳回升级申请');
      rejectVisible.value = false;
      await loadList();
      done(true);
    } else {
      Message.error(res.msg || '驳回失败');
      done(false);
    }
  } catch (e) {
    console.error(e);
    Message.error('驳回失败');
    done(false);
  } finally {
    rejecting.value = false;
  }
};

onMounted(loadList);
</script>

<style scoped lang="less">
.upgrade-review-page {
  padding: 0 20px 20px;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 8px 0 16px;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: var(--color-text-1);
}

.page-subtitle {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--color-text-3);
}

.review-card {
  border-radius: 8px;
}

.review-info {
  display: flex;
  flex-direction: column;
  line-height: 1.5;
}

.review-time {
  color: var(--color-text-3);
  font-size: 12px;
}

.ellipsis {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: bottom;
}

.muted {
  color: var(--color-text-3);
}

.reject-tip {
  margin: 0 0 12px;
  color: var(--color-text-2);
}
</style>
