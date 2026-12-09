import { ref } from 'vue';
import { getCaptcha } from '@/api/MyApi/user';

/**
 * 图片验证码状态：每次登录/发码失败后调用 refreshCaptcha，
 * 后端验证码为一次性，刷新后旧码必然失效。
 */
export default function useImageCaptcha() {
  const captchaId = ref('');
  const captchaImage = ref('');
  const captchaLoading = ref(false);

  const refreshCaptcha = async () => {
    captchaLoading.value = true;
    try {
      const res: any = await getCaptcha();
      if (res.code === 200 && res.data) {
        captchaId.value = res.data.captchaId;
        captchaImage.value = res.data.image;
      }
    } catch (e) {
      // 验证码接口失败不阻塞页面，用户可点击图片重试
      console.error(e);
    } finally {
      captchaLoading.value = false;
    }
  };

  return { captchaId, captchaImage, captchaLoading, refreshCaptcha };
}
