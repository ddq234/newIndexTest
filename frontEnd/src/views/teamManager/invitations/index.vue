<template>
  <div class="invitations-page">
    <div class="page-header">
      <div class="header-left">
        <h2 class="page-title">团队邀请</h2>
        <p class="page-subtitle">
          接受邀请后才会加入对应团队；拒绝、撤回或过期都不会产生团队关系。
        </p>
      </div>
      <a-button size="small" :loading="loading" @click="loadAll">
        <template #icon><icon-refresh /></template>
        刷新
      </a-button>
    </div>

    <a-card :bordered="false" class="invitation-card">
      <a-tabs v-model:active-key="activeTab" type="line">
        <a-tab-pane key="received" title="我收到的邀请">
          <a-table
            :data="receivedList"
            :loading="receivedLoading"
            :pagination="{ pageSize: 10, showTotal: true }"
            row-key="id"
            stripe
          >
            <template #columns>
              <a-table-column title="团队" :width="180">
                <template #cell="{ record }">
                  <span v-if="record.teamName">{{ record.teamName }}</span>
                  <a-tag v-else size="small" color="gray">团队已解散</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="邀请人" data-index="inviterName" :width="120" />
              <a-table-column title="同时加入项目" :width="200">
                <template #cell="{ record }">
                  <template v-if="record.projectName">
                    <span>{{ record.projectName }}</span>
                    <a-tag v-if="record.projectRoleName" size="small" color="arcoblue" style="margin-left: 6px">
                      {{ record.projectRoleName }}
                    </a-tag>
                  </template>
                  <span v-else class="muted">仅加入团队</span>
                </template>
              </a-table-column>
              <a-table-column title="过期时间" :width="170">
                <template #cell="{ record }">{{ formatExpire(record.expireAt) }}</template>
              </a-table-column>
              <a-table-column title="状态" :width="100">
                <template #cell="{ record }">
                  <a-tag size="small" :color="statusMeta(record.status).color">
                    {{ statusMeta(record.status).text }}
                  </a-tag>
                </template>
              </a-table-column>
              <a-table-column title="邀请时间" :width="160">
                <template #cell="{ record }">{{ formatDate(record.createdAt) }}</template>
              </a-table-column>
              <a-table-column title="操作" :width="150" fixed="right">
                <template #cell="{ record }">
                  <a-space v-if="canRespond(record)">
                    <a-button type="primary" size="small" @click="handleAccept(record)">
                      接受
                    </a-button>
                    <a-button size="small" status="danger" @click="handleReject(record)">
                      拒绝
                    </a-button>
                  </a-space>
                  <span v-else class="muted">-</span>
                </template>
              </a-table-column>
            </template>
            <template #empty>
              <a-empty description="暂无团队邀请" />
            </template>
          </a-table>
        </a-tab-pane>

        <a-tab-pane key="sent" title="我发出的邀请">
          <a-table
            :data="sentList"
            :loading="sentLoading"
            :pagination="{ pageSize: 10, showTotal: true }"
            row-key="id"
            stripe
          >
            <template #columns>
              <a-table-column title="团队" :width="180">
                <template #cell="{ record }">
                  <span v-if="record.teamName">{{ record.teamName }}</span>
                  <a-tag v-else size="small" color="gray">团队已解散</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="被邀请人" data-index="inviteeName" :width="120" />
              <a-table-column title="同时加入项目" :width="200">
                <template #cell="{ record }">
                  <template v-if="record.projectName">
                    <span>{{ record.projectName }}</span>
                    <a-tag v-if="record.projectRoleName" size="small" color="arcoblue" style="margin-left: 6px">
                      {{ record.projectRoleName }}
                    </a-tag>
                  </template>
                  <span v-else class="muted">仅加入团队</span>
                </template>
              </a-table-column>
              <a-table-column title="过期时间" :width="170">
                <template #cell="{ record }">{{ formatExpire(record.expireAt) }}</template>
              </a-table-column>
              <a-table-column title="状态" :width="100">
                <template #cell="{ record }">
                  <a-tag size="small" :color="statusMeta(record.status).color">
                    {{ statusMeta(record.status).text }}
                  </a-tag>
                </template>
              </a-table-column>
              <a-table-column title="邀请时间" :width="160">
                <template #cell="{ record }">{{ formatDate(record.createdAt) }}</template>
              </a-table-column>
              <a-table-column title="操作" :width="120" fixed="right">
                <template #cell="{ record }">
                  <a-button
                    v-if="record.status === 0"
                    type="text"
                    size="small"
                    status="danger"
                    @click="handleRevoke(record)"
                  >
                    撤回
                  </a-button>
                  <span v-else class="muted">-</span>
                </template>
              </a-table-column>
            </template>
            <template #empty>
              <a-empty description="暂无发出的邀请" />
            </template>
          </a-table>
        </a-tab-pane>
      </a-tabs>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import dayjs from 'dayjs';
import { Message, Modal } from '@arco-design/web-vue';
import useTeamStore from '@/store/modules/team';
import {
  acceptInvitation,
  getMyInvitations,
  getSentInvitations,
  rejectInvitation,
  revokeInvitation,
} from '@/api/MyApi/team';

interface InvitationItem {
  id: number;
  teamId: number;
  teamName?: string;
  inviterName?: string;
  inviteeName?: string;
  projectId?: number;
  projectName?: string;
  projectRoleName?: string;
  assignAsProjectAdmin?: number;
  status: number;
  expireAt?: string;
  createdAt?: string;
  respondedAt?: string;
}

const router = useRouter();
const teamStore = useTeamStore();

const activeTab = ref('received');
const loading = ref(false);
const receivedLoading = ref(false);
const sentLoading = ref(false);
const receivedList = ref<InvitationItem[]>([]);
const sentList = ref<InvitationItem[]>([]);

const formatDate = (date?: string) => (date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-');
const formatExpire = (date?: string) => (date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '长期有效');

const statusMeta = (status: number) => {
  switch (status) {
    case 0:
      return { text: '待接受', color: 'orange' };
    case 1:
      return { text: '已接受', color: 'green' };
    case 2:
      return { text: '已拒绝', color: 'red' };
    case 3:
      return { text: '已撤回', color: 'gray' };
    case 4:
      return { text: '已过期', color: 'gray' };
    default:
      return { text: '未知', color: 'gray' };
  }
};

// 过期由后端自动落库为状态 4，前端只按状态判断，避免浏览器时区与服务器不一致
const canRespond = (record: InvitationItem) => record.status === 0;

const loadReceived = async () => {
  receivedLoading.value = true;
  try {
    const res: any = await getMyInvitations();
    if (res.code === 200) {
      receivedList.value = res.data || [];
    } else {
      receivedList.value = [];
      Message.error(res.msg || '加载收到的邀请失败');
    }
  } catch (e) {
    console.error(e);
    receivedList.value = [];
    Message.error('加载收到的邀请失败');
  } finally {
    receivedLoading.value = false;
  }
};

const loadSent = async () => {
  sentLoading.value = true;
  try {
    const res: any = await getSentInvitations();
    if (res.code === 200) {
      sentList.value = res.data || [];
    } else {
      sentList.value = [];
      Message.error(res.msg || '加载发出的邀请失败');
    }
  } catch (e) {
    console.error(e);
    sentList.value = [];
    Message.error('加载发出的邀请失败');
  } finally {
    sentLoading.value = false;
  }
};

const loadAll = async () => {
  loading.value = true;
  await Promise.all([loadReceived(), loadSent()]);
  loading.value = false;
};

const handleAccept = (record: InvitationItem) => {
  Modal.confirm({
    title: '接受团队邀请',
    content: `确认加入团队「${record.teamName || '已解散团队'}」吗？`,
    okText: '接受',
    cancelText: '取消',
    onOk: async () => {
      try {
        const res: any = await acceptInvitation({ id: record.id, teamId: record.teamId });
        if (res.code !== 200) {
          Message.error(res.msg || '接受邀请失败');
          await loadReceived();
          return;
        }
        Message.success(res.msg || '已加入团队');
        window.dispatchEvent(new CustomEvent('team-invitations-changed'));
        await loadReceived();
        if (res.data?.teamId && res.data?.teamName) {
          const projectNote =
            res.data.projectRoleApplied === false
              ? '项目角色未自动分配，请联系团队管理员。'
              : '';
          Modal.success({
            title: '已加入团队',
            content: `你现在是团队「${res.data.teamName}」的成员。${projectNote}`,
            okText: '进入团队',
            cancelText: '留在当前页',
            onOk: async () => {
              await teamStore.setTeam(String(res.data.teamId), res.data.teamName);
              router.push({ name: 'TeamWorkspace' });
            },
          });
        }
      } catch (e) {
        console.error(e);
        Message.error('接受邀请失败');
      }
    },
  });
};

const handleReject = (record: InvitationItem) => {
  Modal.confirm({
    title: '拒绝团队邀请',
    content: `确认拒绝加入团队「${record.teamName || '已解散团队'}」吗？拒绝后不会加入该团队。`,
    okText: '拒绝',
    cancelText: '取消',
    okButtonProps: { status: 'danger' },
    onOk: async () => {
      try {
        const res: any = await rejectInvitation({ id: record.id, teamId: record.teamId });
        if (res.code !== 200) {
          Message.error(res.msg || '拒绝邀请失败');
          await loadReceived();
          return;
        }
        Message.success(res.msg || '已拒绝邀请');
        window.dispatchEvent(new CustomEvent('team-invitations-changed'));
        await loadReceived();
      } catch (e) {
        console.error(e);
        Message.error('拒绝邀请失败');
      }
    },
  });
};

const handleRevoke = (record: InvitationItem) => {
  Modal.confirm({
    title: '撤回团队邀请',
    content: `确认撤回对「${record.inviteeName || '该用户'}」的团队「${
      record.teamName || '已解散团队'
    }」邀请吗？撤回后对方将无法接受。`,
    okText: '撤回',
    cancelText: '取消',
    okButtonProps: { status: 'danger' },
    onOk: async () => {
      try {
        const res: any = await revokeInvitation({ id: record.id, teamId: record.teamId });
        if (res.code !== 200) {
          Message.error(res.msg || '撤回邀请失败');
          await loadSent();
          return;
        }
        Message.success(res.msg || '已撤回邀请');
        await loadSent();
      } catch (e) {
        console.error(e);
        Message.error('撤回邀请失败');
      }
    },
  });
};

onMounted(loadAll);
</script>

<style scoped lang="less">
.invitations-page {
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

.invitation-card {
  border-radius: 8px;
}

.muted {
  color: var(--color-text-3);
}
</style>
