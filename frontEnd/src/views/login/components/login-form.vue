<template>
  <div class="login-form-wrapper">
    <div class="login-form-title">{{ $t('login.form.title') }}</div>
    <div class="login-form-sub-title">{{ $t('login.form.subTitle') }}</div>
    <a-form
        ref="loginForm"
        :model="userInfo"
        class="login-form"
        layout="vertical"
        @submit="handleSubmit"
    >
      <a-form-item
          field="username"
          :rules="[{ required: true, message: $t('login.form.userName.errMsg') }]"
          :validate-trigger="['change', 'blur']"
          hide-label
      >
        <a-input
            v-model="userInfo.username"
            :placeholder="$t('login.form.userName.placeholder')"
        >
          <template #prefix>
            <icon-user/>
          </template>
        </a-input>
      </a-form-item>
      <a-form-item
          field="password"
          :rules="[{ required: true, message: $t('login.form.password.errMsg') }]"
          :validate-trigger="['change', 'blur']"
          hide-label
      >
        <a-input-password
            v-model="userInfo.password"
            :placeholder="$t('login.form.password.placeholder')"
            allow-clear
        >
          <template #prefix>
            <icon-lock/>
          </template>
        </a-input-password>
      </a-form-item>
      <a-space :size="16" direction="vertical">
        <div class="login-form-password-actions">
          <a-checkbox
              :model-value="loginConfig.rememberPassword"
              @change="setRememberPassword as any"
          >
            {{ $t('login.form.rememberPassword') }}
          </a-checkbox>
          <a-link @click="handleForgetPassword">{{ $t('login.form.forgetPassword') }}</a-link>
        </div>
        <a-button type="primary" html-type="submit" long :loading="loading">
          {{ $t('login.form.login') }}
        </a-button>
      </a-space>
    </a-form>
    <div v-if="registerEnabled" class="login-form-register">
      <span>{{ $t('login.form.noAccount') }}</span>
      <a-link @click="registerVisible = true">{{ $t('login.form.register') }}</a-link>
    </div>
    <RegisterModal v-model:visible="registerVisible" @success="handleRegisterSuccess"/>
  </div>
</template>

<script lang="ts" setup>
import {onMounted, reactive, ref} from 'vue';
import {useRouter} from 'vue-router';
import {Message} from '@arco-design/web-vue';
import {ValidatedError} from '@arco-design/web-vue/es/form/interface';
import {useI18n} from 'vue-i18n';
import {useStorage} from '@vueuse/core';
import {useUserStore} from '@/store';
import useLoading from '@/hooks/loading';
import {getAuthPublicConfig} from '@/api/MyApi/user';
import type {LoginData} from '@/api/MyApi/user';
import RegisterModal from './register-modal.vue';

const router = useRouter();
const {t} = useI18n();
const {loading, setLoading} = useLoading();
const userStore = useUserStore();

const loginConfig = useStorage('login-config', {
  rememberPassword: true,
  username: '',
  password: '',
});
const userInfo = reactive({
  username: loginConfig.value.username,
  password: loginConfig.value.password,
});

const handleSubmit = async ({
                              errors,
                              values,
                            }: {
  errors: Record<string, ValidatedError> | undefined;
  values: Record<string, any>;
}) => {
  if (loading.value) return;
  if (!errors) {
    await doLogin(values as LoginData);
  }
};

const doLogin = async (credentials: LoginData) => {
  setLoading(true);
  try {
    await userStore.login(credentials);
    // 拉取当前登录用户信息（role 等），供后续 isSuperAdmin 等判断使用
    await userStore.info();
    const {rememberPassword} = loginConfig.value;
    // 实际生产环境需要进行加密存储。
    // The actual production environment requires encrypted storage.
    loginConfig.value.username = rememberPassword ? credentials.username : '';
    loginConfig.value.password = rememberPassword ? credentials.password : '';

    // 登录成功后根据角色进入不同首页
    if (userStore.role === 'super_admin') {
      await router.push({ name: 'AdminOverview' });
    } else {
      await router.push({ name: 'TeamWorkspace' });
    }
    Message.success(t('login.form.login.success'));
  } finally {
    setLoading(false);
  }
};


const setRememberPassword = (value: boolean) => {
  loginConfig.value.rememberPassword = value;
};

const handleForgetPassword = () => {
  Message.info('忘记密码请联系管理员重置');
};

// 注册入口由后端开关决定：REGISTER_ENABLED + SMS_ENABLED 都打开才显示
const registerEnabled = ref(false);
const registerVisible = ref(false);

onMounted(async () => {
  try {
    const res: any = await getAuthPublicConfig();
    registerEnabled.value = !!res?.data?.registerEnabled;
  } catch (e) {
    // 开关查询失败按「不显示注册入口」处理，不能影响正常登录
    registerEnabled.value = false;
  }
});

const handleRegisterSuccess = async ({username, password}: { username: string; password: string }) => {
  registerVisible.value = false;
  try {
    await doLogin({username, password});
  } catch (e) {
    // 自动登录失败时回填用户名，让用户可以直接手动登录
    userInfo.username = username;
    userInfo.password = '';
  }
};
</script>

<style lang="less" scoped>
.login-form {
  margin-top: 24px;

  &-wrapper {
    width: 380px;
    padding: 40px;
    background: #ffffff;
    border: 1px solid var(--color-border-2);
    border-radius: 12px;
    box-shadow: 0 12px 32px -12px rgba(29, 78, 216, 0.12);
  }

  &-title {
    color: var(--color-text-1);
    font-weight: 600;
    font-size: 28px;
    line-height: 36px;
    letter-spacing: -0.01em;
  }

  &-sub-title {
    margin-top: 8px;
    color: var(--color-text-3);
    font-size: 15px;
    line-height: 24px;
  }

  &-error-msg {
    height: 32px;
    color: rgb(var(--red-6));
    line-height: 32px;
  }

  &-register {
    margin-top: 16px;
    text-align: center;
    font-size: 14px;
    color: var(--color-text-3);

    :deep(.arco-link) {
      margin-left: 4px;
    }
  }

  &-password-actions {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  // 控件节奏统一：输入框与按钮同高 44px、同圆角
  :deep(.arco-input-wrapper),
  :deep(.arco-input-password) {
    height: 44px;
    border-radius: 8px;
  }

  :deep(.arco-btn) {
    height: 44px;
    font-size: 16px;
    border-radius: 8px;
  }

  :deep(.arco-link) {
    &:focus-visible {
      outline: 2px solid rgb(var(--primary-6));
      outline-offset: 2px;
      border-radius: 4px;
    }
  }
}
</style>
