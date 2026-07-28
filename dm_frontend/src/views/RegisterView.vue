<!--
  회원가입 페이지
  Figma: 206:743 "1-3. 회원가입 (Relationship Prism)"
-->
<script setup>
import { ref } from 'vue'
import { RouterLink } from 'vue-router'
import FormField from '@/components/common/FormField.vue'
import BaseButton from '@/components/common/BaseButton.vue'

const form = ref({
  name: '',
  nickname: '',
  email: '',
  password: '',
  passwordConfirm: '',
})

// 이메일 인증 완료 여부 (Figma 206:779 VerifyBox — 인증 후에만 보이는 상태)
const emailVerified = ref(false)

function requestEmailVerification() {
  // TODO: 백엔드 인증 API 연결 (api/auth.js)
}

function submit() {
  // TODO: 백엔드 회원가입 API 연결 (api/auth.js)
}
</script>

<template>
  <div class="page">
    <div class="column">
      <h1 class="title">회원가입</h1>
      <p class="subtitle">채팅 데이터로 나를 발견해보세요</p>

      <FormField
        v-model="form.name"
        class="field-name"
        label="이름"
        placeholder="실명을 입력하세요"
      />

      <FormField
        v-model="form.nickname"
        class="field-gap"
        label="닉네임"
        optional-text="(선택)"
        placeholder="입력하지 않으면 이름으로 설정돼요"
      />

      <FormField
        v-model="form.email"
        class="field-gap"
        label="이메일"
        type="email"
        placeholder="이메일을 입력하세요"
        helper="회원가입을 위해 이메일 인증이 필요해요."
      >
        <template #suffix>
          <BaseButton variant="gradient" size="sm" @click="requestEmailVerification">
            인증하기
          </BaseButton>
        </template>
      </FormField>

      <!-- 인증 완료 후에만 표시 -->
      <div v-if="emailVerified" class="verify-box">
        <span class="verify-icon">✓</span>
        <span>이메일 인증이 완료됐어요</span>
      </div>

      <FormField
        v-model="form.password"
        class="field-gap"
        label="비밀번호"
        type="password"
        placeholder="영문, 숫자, 특수문자 포함 8자 이상"
        helper="영문자, 숫자, 특수문자를 모두 포함해야 해요."
      />

      <FormField
        v-model="form.passwordConfirm"
        class="field-gap"
        label="비밀번호 확인"
        type="password"
        placeholder="비밀번호를 다시 입력하세요"
      />

      <BaseButton class="submit-btn" variant="gradient" block @click="submit">
        회원가입
      </BaseButton>

      <div class="login-row">
        <span class="login-text">이미 계정이 있으신가요?</span>
        <RouterLink to="/login" class="login-link">로그인</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* Figma 206:747 — 화면 가운데 정렬 */
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
}

/* Figma 206:748 Column — 폭 504px, 위아래 48px */
.column {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 504px;
  max-width: 100%;
  padding: 48px 0;
}

/* 206:749 = 38.4px 스페이서를 margin 으로 대체 */
.title {
  margin-top: 38.4px;
  width: 100%;
  font-size: 26.4px;
  font-weight: 700;
  color: var(--dm-text-heading);
  text-align: center;
  line-height: var(--dm-lh-tight);
}
/* 206:751 = 4.8px 스페이서 */
.subtitle {
  margin-top: 4.8px;
  width: 100%;
  font-size: 15.6px;
  color: var(--dm-text-muted);
  text-align: center;
  line-height: var(--dm-lh-tight);
}

/* 부제목과 첫 필드 사이 간격 없음 (206:753 은 hidden) */
.field-name {
  margin-top: 0;
}
/* 206:759 / 766 / 783 / 790 = 19.2px 스페이서 */
.field-gap {
  margin-top: 19.2px;
}

/* 인증 완료 박스 (hidden 노드라 스타일은 토큰 기준으로 구성) */
.verify-box {
  display: flex;
  align-items: center;
  gap: 9.6px;
  width: 100%;
  height: 48px;
  margin-top: 9.6px;
  padding: 0 19.2px;
  border-radius: var(--dm-radius-lg);
  background: var(--dm-spring-green-77-35);
  color: var(--dm-spring-green-40);
  font-size: 15.6px;
}
.verify-icon {
  width: 19.2px;
  height: 19.2px;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 206:796 = 33.6px 스페이서 */
.submit-btn {
  margin-top: 33.6px;
}

/* 206:799 = 28.8px 스페이서 */
.login-row {
  display: flex;
  justify-content: center;
  gap: 4.8px;
  margin-top: 28.8px;
  width: 100%;
  font-size: 15.6px;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.login-text {
  color: var(--dm-text-muted);
}
.login-link {
  font-weight: 500;
  color: var(--dm-text-heading);
  text-decoration: underline;
}

@media (max-width: 560px) {
  .column {
    padding: 48px 20px;
  }
}
</style>
