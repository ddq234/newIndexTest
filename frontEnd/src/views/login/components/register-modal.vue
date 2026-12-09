<template>
  <a-modal
      v-model:visible="visible"
      :title="$t('login.register.title')"
      :mask-closable="false"
      :width="420"
      @cancel="handleCancel"
  >
    <a-form ref="formRef" :model="form" layout="vertical" @submit="handleSubmit">
      <a-form-item
          field="phone"
          :rules="[
            { required: true, message: $t('login.register.phone.errMsg') },
            { match: /^1[3-9]\d{9}$/, message: $t('login.register.phone.formatErr') },
          ]"
          hide-label
      >
        <a-input
            v-model="form.phone"
            :placeholder="$t('login.register.phone.placeholder')"
            :max-length="11"
            allow-clear
        >
          <template #prefix>
            <icon-mobile/>
          </template>
        </a-input>
      </a-form-item>

      <a-form-item hide-label>
        <div class="captcha-row">
          <a-input
              v-model="form.captchaCode"
              :placeholder="$t('login.register.captcha.placeholder')"
              :max-length="4"
              allow-clear
          >
            <template #prefix>
              <icon-safe/>
            </template>
          </a-input>
          <a-tooltip :content="$t('login.form.captcha.refresh')">
            <span class="captcha-img-wrap" @click="refreshCaptcha">
              <img
                  v-if="captchaImage"
                  :src="captchaImage"
                  class="captcha-img"
                  :alt="$t('login.register.captcha.placeholder')"
              />
              <span v-else class="captcha-placeholder">点击刷新</span>
            </span>
          </a-tooltip>
        </div>
      </a-form-item>

      <a-form-item
          field="code"
          :rules="[{ required: true, message: $t('login.register.code.errMsg') }]"
          hide-label
      >
        <div class="code-row">
          <a-input
              v-model="form.code"
              :placeholder="$t('login.register.code.placeholder')"
              :max-length="6"
              allow-clear
          >
            <template #prefix>
              <icon-safe/>
            </template>
          </a-input>
          <a-button
              class="code-btn"
              :disabled="countdown > 0"
              :loading="sending"
              @click="handleSendCode"
          >
            {{ countdown > 0 ? $t('login.register.code.resend', {seconds: countdown}) : $t('login.register.code.send') }}
          </a-button>
        </div>
      </a-form-item>

      <a-form-item
          field="username"
          :rules="[
            { required: true, message: $t('login.form.userName.errMsg') },
            { minLength: 5, maxLength: 20, message: $t('login.register.username.lengthErr') },
            { match: /^[a-zA-Z0-9_]+$/, message: $t('login.register.username.formatErr') },
          ]"
          hide-label
      >
        <a-input
            v-model="form.username"
            :placeholder="$t('login.register.username.placeholder')"
            allow-clear
        >
          <template #prefix>
            <icon-user/>
          </template>
        </a-input>
      </a-form-item>

      <a-form-item
          field="password"
          :rules="[
            { required: true, message: $t('login.form.password.errMsg') },
            { minLength: 6, maxLength: 20, message: $t('login.register.password.lengthErr') },
            { match: /^[a-zA-Z0-9_]+$/, message: $t('login.register.password.formatErr') },
          ]"
          hide-label
      >
        <a-input-password
            v-model="form.password"
            :placeholder="$t('login.register.password.placeholder')"
            allow-clear
        >
          <template #prefix>
            <icon-lock/>
          </template>
        </a-input-password>
      </a-form-item>

      <a-form-item
          field="confirmPassword"
          :rules="[
            { required: true, message: $t('login.register.confirmPassword.errMsg') },
            { validator: checkConfirmPassword, message: $t('login.register.confirmPassword.mismatch') },
          ]"
          hide-label
      >
        <a-input-password
            v-model="form.confirmPassword"
            :placeholder="$t('login.register.confirmPassword.placeholder')"
            allow-clear
        >
          <template #prefix>
            <icon-lock/>
          </template>
        </a-input-password>
      </a-form-item>
    </a-form>

    <template #footer>
      <a-button @click="handleCancel">{{ $t('login.register.cancel') }}</a-button>
      <a-button type="primary" :loading="submitting" @click="handleSubmit">
        {{ $t('login.register.submit') }}
      </a-button>
    </template>
  </a-modal>
</template>

<script lang="ts" setup>
import {computed, onBeforeUnmount, reactive, ref, watch} from 'vue';
import {Message} from '@arco-design/web-vue';
import type {FormInstance} from '@arco-design/web-vue';
import {register as registerUser, sendSmsCode} from '@/api/MyApi/user';
import useImageCaptcha from '@/hooks/useImageCaptcha';

const props = defineProps<{ visible: boolean }>();
const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void;
  (e: 'success', payload: { username: string; password: string }): void;
}>();

const visible = computed({
  get: () => props.visible,
  set: (value: boolean) => emit('update:visible', value),
});

const formRef = ref<FormInstance>();
const form = reactive({
  phone: '',
  captchaCode: '',
  code: '',
  username: '',
  password: '',
  confirmPassword: '',
});

const { captchaId, captchaImage, refreshCaptcha } = useImageCaptcha();

const sending = ref(false);
const submitting = ref(false);
const countdown = ref(0);
let countdownTimer: ReturnType<typeof setInterval> | null = null;

// 关闭弹窗时重置表单和倒计时，避免下次打开残留上一次的验证码
watch(visible, (value) => {
  if (value) {
    form.captchaCode = '';
    refreshCaptcha();
  } else {
    formRef.value?.resetFields();
    form.code = '';
    form.password = '';
    form.confirmPassword = '';
    form.captchaCode = '';
  }
});

onBeforeUnmount(() => {
  if (countdownTimer) {
    clearInterval(countdownTimer);
  }
});

const startCountdown = () => {
  countdown.value = 60;
  if (countdownTimer) {
    clearInterval(countdownTimer);
  }
  countdownTimer = setInterval(() => {
    countdown.value -= 1;
    if (countdown.value <= 0 && countdownTimer) {
      clearInterval(countdownTimer);
      countdownTimer = null;
    }
  }, 1000);
};

const checkConfirmPassword = (value: string, callback: (error?: string) => void) => {
  if (value !== form.password) {
    callback('mismatch');
    return;
  }
  callback();
};

const handleSendCode = async () => {
  if (sending.value || countdown.value > 0) {
    return;
  }
  const errors = await formRef.value?.validateField('phone');
  if (errors) {
    return;
  }
  if (!form.captchaCode.trim()) {
    Message.warning('请输入图片验证码');
    return;
  }
  sending.value = true;
  try {
    const res: any = await sendSmsCode({
      phone: form.phone,
      captchaId: captchaId.value,
      captchaCode: form.captchaCode,
    });
    Message.success(res?.msg || '验证码已发送');
    startCountdown();
    // 图片验证码已被后端消费，立即换一张供下次发送使用
    form.captchaCode = '';
    await refreshCaptcha();
  } catch (e) {
    // 发码失败（图片验证码错误/频率限制/IP 封禁）都刷新图片验证码
    form.captchaCode = '';
    await refreshCaptcha();
  } finally {
    sending.value = false;
  }
};

const handleSubmit = async () => {
  if (submitting.value) {
    return;
  }
  const errors = await formRef.value?.validate();
  if (errors) {
    return;
  }
  submitting.value = true;
  try {
    const res: any = await registerUser({
      username: form.username,
      password: form.password,
      phone: form.phone,
      code: form.code,
    });
    Message.success(res?.msg || '注册成功');
    emit('success', {username: form.username, password: form.password});
    visible.value = false;
  } catch (e) {
    // 短信验证码错误等失败后刷新图片验证码，方便重新获取短信
    form.captchaCode = '';
    await refreshCaptcha();
  } finally {
    submitting.value = false;
  }
};

const handleCancel = () => {
  visible.value = false;
};
</script>

<style lang="less" scoped>
.code-row {
  display: flex;
  gap: 8px;
  width: 100%;

  :deep(.arco-input-wrapper) {
    flex: 1;
  }
}

.captcha-row {
  display: flex;
  gap: 8px;
  width: 100%;

  :deep(.arco-input-wrapper) {
    flex: 1;
  }
}

.captcha-img-wrap {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 120px;
  height: 40px;
  cursor: pointer;
  border: 1px solid var(--color-border-2);
  border-radius: 4px;
  overflow: hidden;
  background: var(--color-fill-2);
}

.captcha-img {
  width: 120px;
  height: 40px;
  display: block;
}

.captcha-placeholder {
  font-size: 12px;
  color: var(--color-text-3);
}

.code-btn {
  flex: none;
  min-width: 104px;
}
</style>
