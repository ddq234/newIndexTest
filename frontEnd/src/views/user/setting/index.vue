<template>
  <div class="setting-page">
    <a-row class="user-panel-row">
      <a-col :span="24">
        <UserPanel/>
      </a-col>
    </a-row>
    <a-row class="code-row">
      <a-col :span="24">
        <a-card :bordered="false" class="code-card">
          <a-space :size="16" align="center" wrap>
            <div class="code-label">
              <span class="code-title">我的个人码</span>
              <span class="code-hint">
                团队管理员可使用此码邀请你加入团队，请勿公开分享
              </span>
            </div>
            <a-input
              :model-value="personalCode"
              readonly
              placeholder="加载中..."
              class="code-value"
            />
            <a-button type="outline" :disabled="!personalCode" @click="copyPersonalCode">
              <template #icon><icon-copy /></template>
              复制
            </a-button>
          </a-space>
        </a-card>
      </a-col>
    </a-row>
    <a-row class="tabs-row">
      <a-col :span="24">
        <a-tabs class="setting-tabs" default-active-key="1" type="rounded">
          <a-tab-pane key="1" title="基础信息">
            <BasicInformation v-if="userInfo!=null" :user-info="userInfo" @refreshUserInfo="resetUserInfo"/>
          </a-tab-pane>
          <a-tab-pane key="2" title="安全设置">
            <SecuritySettings/>
          </a-tab-pane>
          <a-tab-pane key="3" title="我的项目">
            <MyProject/>
          </a-tab-pane>
          <a-tab-pane key="4" title="我的团队">
            <MyTeam/>
          </a-tab-pane>
          <a-tab-pane key="5" title="最新消息">
            <LatestNotification/>
          </a-tab-pane>
        </a-tabs>
      </a-col>
    </a-row>
  </div>
</template>

<script lang="ts">
  // 组件名需与路由 name 一致，供页签 keep-alive :include 匹配缓存
  export default { name: 'Setting' };
</script>

<script lang="ts" setup>
import {ref, onMounted} from 'vue';
import {Message} from '@arco-design/web-vue';
import {useUserStore} from '@/store';
import {getMyUserCode} from '@/api/MyApi/user';
import {cloneDeep} from 'lodash-es'
import UserPanel from "@/views/user/setting/components/user-panel.vue";
import SecuritySettings from "@/views/user/setting/components/security-settings.vue";
import BasicInformation from "@/views/user/setting/components/basic-information.vue";
import MyProject from "@/views/user/setting/components/my-project.vue";
import MyTeam from "@/views/user/setting/components/my-team.vue";
import LatestNotification from "@/views/user/setting/components/latest-notification.vue";


const userStore = useUserStore();
const userInfo = ref(null);
const personalCode = ref('');

onMounted(async () => {
  await Promise.all([resetUserInfo(), loadPersonalCode()]);
});

const loadPersonalCode = async () => {
  try {
    const res: any = await getMyUserCode();
    if (res.code === 200) {
      personalCode.value = res.data || '';
    }
  } catch (e) {
    console.error(e);
  }
};

const copyPersonalCode = async () => {
  if (!personalCode.value) return;
  const text = personalCode.value;
  try {
    // 优先使用异步剪贴板（仅 HTTPS/localhost 等安全上下文可用）
    await navigator.clipboard.writeText(text);
    Message.success('个人码已复制');
  } catch (e) {
    // HTTP 内网部署等非安全上下文下 navigator.clipboard 不可用，降级为临时 textarea + execCommand
    const textarea = document.createElement('textarea');
    textarea.value = text;
    textarea.style.position = 'fixed';
    textarea.style.top = '-9999px';
    textarea.style.left = '-9999px';
    textarea.style.opacity = '0';
    textarea.setAttribute('readonly', '');
    document.body.appendChild(textarea);
    textarea.select();
    textarea.setSelectionRange(0, text.length);
    let copied = false;
    try {
      copied = document.execCommand('copy');
    } catch (err) {
      copied = false;
    }
    document.body.removeChild(textarea);
    if (copied) {
      Message.success('个人码已复制');
    } else {
      Message.warning('复制失败，请手动选择复制');
    }
  }
};

const resetUserInfo = async () => {
  await userStore.info(); // 从后端获取最新用户信息并存入 store
  // 深拷贝一份，避免与 store 共享引用
  userInfo.value = cloneDeep(userStore.userInfo);
};

</script>

<style scoped lang="less">
.setting-page {
  padding: 0 20px 20px;
  display: flex;
  flex-direction: column;
  height: var(--page-container-height, calc(100vh - 60px));
}

.user-panel-row {
  flex: 0 0 auto;
  margin-bottom: 16px;
}

.code-row {
  flex: 0 0 auto;
  margin-bottom: 16px;
}

.code-card {
  border-radius: 4px;
}

.code-label {
  display: flex;
  flex-direction: column;
}

.code-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text-1);
}

.code-hint {
  margin-top: 2px;
  font-size: 12px;
  color: var(--color-text-3);
}

.code-value {
  width: 200px;
  font-family: monospace;
  letter-spacing: 2px;
}

.tabs-row {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.tabs-row :deep(.arco-col) {
  height: 100%;
}

.setting-tabs {
  height: 100%;
  display: flex;
  flex-direction: column;
  padding: 20px 0 0 20px;
  background-color: var(--color-bg-2);
  border-radius: 4px;
}

.setting-tabs :deep(.arco-tabs-content) {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-text-4) transparent;
  padding-right: 20px;
}

:deep(.section-title) {
  margin-top: 0;
  margin-bottom: 16px;
  font-size: 14px;
}
</style>
