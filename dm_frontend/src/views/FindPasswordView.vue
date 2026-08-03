<!--
  비밀번호 찾기 페이지
  로그인 화면의 "비밀번호 찾기" 링크로 들어온다.
  가입한 이메일을 넣으면 재설정 메일을 보내준다. (POST /auth/password-resets)
-->
<script setup>
import { ref } from 'vue'
import { RouterLink } from 'vue-router'
import * as authApi from '@/api/auth'
import { useToastStore } from '@/stores/toast'
import FormField from '@/components/common/FormField.vue'
import BaseButton from '@/components/common/BaseButton.vue'

const toast = useToastStore()

const email = ref('')
const sending = ref(false)
// 메일을 보낸 뒤에는 입력 폼 대신 안내 문구를 보여준다
const sent = ref(false)

async function submit() {
  if (!email.value) {
    toast.show('가입할 때 쓴 이메일을 입력해주세요')
    return
  }
  if (sending.value) return
  sending.value = true
  try {
    await authApi.requestPasswordReset(email.value)
    sent.value = true
  } catch (error) {
    toast.show(error.message)
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="column">
      <h1 class="title">비밀번호 찾기</h1>

      <template v-if="!sent">
        <p class="desc">가입한 이메일을 입력하면 비밀번호 재설정 메일을 보내드려요.</p>

        <FormField
          v-model="email"
          class="field"
          label="이메일"
          type="email"
          placeholder="이메일을 입력하세요"
        />

        <BaseButton class="send-btn" variant="gradient" block :disabled="sending" @click="submit">
          {{ sending ? '보내는 중…' : '재설정 메일 보내기' }}
        </BaseButton>
      </template>

      <!-- 발송 완료 안내 -->
      <div v-else class="sent-box">
        <span class="sent-icon">✉</span>
        <p class="sent-title">메일을 보냈어요</p>
        <p class="sent-desc">
          {{ email }} 로 재설정 메일을 보냈어요.<br />
          메일함(스팸함 포함)을 확인해주세요.
        </p>
      </div>

      <div class="back-row">
        <RouterLink to="/login" class="back-link">로그인으로 돌아가기</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* 로그인 화면과 같은 가운데 정렬 · 같은 폭 */
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
}

.column {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 520px;
  max-width: 100%;
  padding: 40px 0 72px;
}

.title {
  width: 100%;
  font-size: 26px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: center;
}

.desc {
  margin-top: 12px;
  width: 100%;
  font-size: 15px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}

.field {
  margin-top: 32px;
}

.send-btn {
  margin-top: 28px;
}

/* 발송 완료 안내 */
.sent-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  margin-top: 36px;
  width: 100%;
  padding: 32px 24px;
  border-radius: var(--dm-radius-lg);
  background: var(--dm-surface-white-65);
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
}
.sent-icon {
  font-size: 28px;
}
.sent-title {
  font-size: 17px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.sent-desc {
  font-size: 14px;
  line-height: 1.6;
  color: var(--dm-text-muted);
  text-align: center;
}

.back-row {
  margin-top: 32px;
}
.back-link {
  font-size: 14px;
  color: var(--dm-text-muted);
  text-decoration: underline;
}

@media (max-width: 640px) {
  .column {
    padding: 40px 20px 72px;
  }
}
</style>
