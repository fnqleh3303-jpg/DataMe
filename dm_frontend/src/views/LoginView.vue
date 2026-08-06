<!--
  로그인 페이지
  Figma: 206:599 "1-2. 로그인 (Relationship Prism)" / 컬럼 206:604 (600 x 776)
  헤더·푸터는 DefaultLayout 이 담당한다 (회원가입 화면과 동일).
-->
<script setup>
import { ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { SOCIAL_PROVIDERS } from '@/api/auth'
import FormField from '@/components/common/FormField.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import BaseCheckbox from '@/components/common/BaseCheckbox.vue'
import kakaoIcon from '@/assets/icons/kakao.svg'
import naverIcon from '@/assets/icons/naver.svg'
import googleIcon from '@/assets/icons/google.svg'

// 백엔드 로그인(POST /auth/login)이 이메일 기준이라 아이디 대신 이메일을 받는다
const form = ref({
  email: '',
  password: '',
})
const autoLogin = ref(false)
/*
  소셜 로그인을 눌러 화면이 넘어가기 시작하면 채워진다.
  브라우저가 카카오로 이동하기까지 잠깐 틈이 있어, 그 사이 연타로
  인가 요청이 두 번 나가지 않도록 버튼을 잠그는 데 쓴다.
*/
const pendingProvider = ref(null)

// Figma 206:648 — 소셜 로그인 3종
const socials = [
  { key: 'kakao', label: '카카오로 계속하기', icon: kakaoIcon },
  { key: 'naver', label: '네이버로 계속하기', icon: naverIcon },
  { key: 'google', label: 'Google로 계속하기', icon: googleIcon },
]

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

// 요청이 나가 있는 동안 버튼을 잠근다 (연타로 두 번 로그인되는 것 방지)
const submitting = ref(false)

async function submit() {
  if (!form.value.email || !form.value.password) {
    toast.show('이메일과 비밀번호를 입력해주세요')
    return
  }
  if (submitting.value) return
  submitting.value = true

  try {
    await auth.login(form.value.email, form.value.password)

    /*
      분석하려다 로그인 화면으로 넘어온 경우 원래 있던 곳으로 돌려보낸다.
      (인트로가 ?redirect=/#analyze 를 붙여 보낸다)
      그 밖에는 로그인 후 기준 화면인 홈으로 간다.
    */
    const back = typeof route.query.redirect === 'string' ? route.query.redirect : '/home'
    router.push(back)
  } catch (error) {
    // 401 은 자격 문제라 고정 안내문, 그 밖(서버 다운 등)은 서버 메시지를 보여준다
    toast.show(error.status === 401 ? '이메일 또는 비밀번호를 확인해주세요' : error.message)
  } finally {
    submitting.value = false
  }
}

/*
  소셜 로그인 — 화면을 통째로 넘긴다 (fetch 가 아니다).
  카카오 동의 화면을 거쳐 백엔드 콜백까지 다녀와야 쿠키가 심어지므로,
  이 함수를 부르면 이 탭은 여기서 끝나고 돌아온 뒤 main.js 가 이어받는다.

  네이버·구글은 시안에만 있고 백엔드에 등록돼 있지 않다. 눌러도 아무 일이
  없으면 고장으로 보이므로 준비 중임을 알린다.
*/
function loginWith(provider) {
  if (!SOCIAL_PROVIDERS.includes(provider)) {
    toast.show('아직 준비 중이에요. 카카오로 로그인해주세요')
    return
  }

  if (pendingProvider.value) return
  pendingProvider.value = provider

  // 분석하려다 로그인 화면으로 넘어온 경우 돌아갈 곳을 쪽지에 함께 남긴다
  const back = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  auth.startSocialLogin(provider, back)
}
</script>

<template>
  <div class="page">
    <div class="column">
      <h1 class="title">로그인</h1>

      <!-- form 으로 감싸서 입력칸에서 Enter 를 치면 바로 로그인된다 -->
      <form class="login-form" @submit.prevent="submit">
        <FormField
          v-model="form.email"
          class="field-first"
          label="이메일"
          type="email"
          placeholder="이메일을 입력하세요"
        />

        <FormField
          v-model="form.password"
          class="field-gap"
          label="비밀번호"
          type="password"
          placeholder="비밀번호를 입력하세요"
        />

        <!-- 자동 로그인 / 찾기 (206:619) -->
        <div class="opt-row">
          <BaseCheckbox v-model="autoLogin">자동 로그인</BaseCheckbox>
          <!-- 이메일로 로그인해서 아이디 찾기는 없다 -->
          <div class="find-row">
            <RouterLink to="/find-password" class="find-link">비밀번호 찾기</RouterLink>
          </div>
        </div>

        <!-- type 을 안 주면 form 안에서는 submit 버튼이 된다 (클릭 = Enter 와 동일) -->
        <BaseButton class="login-btn" variant="gradient" block :disabled="submitting">
          {{ submitting ? '로그인 중…' : '로그인' }}
        </BaseButton>
      </form>

      <!-- 또는 (206:633) -->
      <div class="div-row">
        <span class="div-line" />
        <span class="div-text">또는</span>
        <span class="div-line" />
      </div>

      <!-- 소셜 로그인 (206:648) -->
      <div class="socials">
        <button
          v-for="s in socials"
          :key="s.key"
          type="button"
          class="social"
          :class="s.key"
          :aria-label="s.label"
          :disabled="!!pendingProvider"
          @click="loginWith(s.key)"
        >
          <img :src="s.icon" alt="" class="social-icon" width="24" height="24" />
        </button>
      </div>

      <!-- 회원가입 안내 (206:665) -->
      <div class="signup-row">
        <span class="signup-text">아직 계정이 없으신가요?</span>
        <RouterLink to="/register" class="signup-link">회원가입</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* Figma 206:603 — 화면 가운데 정렬 */
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
}

/*
  Figma 206:604 Column — 시안(1.25배 확대 스케일)을 그대로 옮겼더니
  데스크톱에서 너무 크게 보여, 회원가입 화면과 같은 기준으로 축소했다.
  (폭 600 → 520, 인풋 lg(60px) → md(48px), 글자도 한 단계씩)
  아래 padding 은 회원가입 링크와 푸터 사이 숨통이다.
*/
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

/* form 은 감싸기용일 뿐 — 컬럼 폭을 그대로 이어받는다 */
.login-form {
  width: 100%;
}

.field-first {
  margin-top: 40px;
}
.field-gap {
  margin-top: 20px;
}

/* 206:619 OptRow */
.opt-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 20px;
  width: 100%;
}
.find-row {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.find-link {
  color: var(--dm-text-muted);
}
.find-sep {
  color: var(--dm-divider-text);
}

.login-btn {
  margin-top: 28px;
}

/* 206:633 DivRow */
.div-row {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-top: 32px;
  width: 100%;
}
.div-line {
  flex: 1 0 0;
  min-width: 0;
  height: 1px;
  background: var(--dm-divider-violet-16);
}
.div-text {
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
}

/*
  206:648 소셜 (206:637 36px + 206:644 15px = 51px)
  Figma 는 절대 좌표(x 169.5 / 265.5 / 361.5, 간격 28.5)로 배치돼 있는데,
  가운데 정렬 + gap 28.5 로 옮겼다. (차이 1.5px 이내)
*/
.socials {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 24px;
  margin-top: 36px;
  width: 100%;
}
.social {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 54px;
  height: 54px;
  border: none;
  border-radius: 14px;
  cursor: pointer;
  transition: filter 0.2s;
}
.social:hover:not(:disabled) {
  filter: brightness(0.96);
}
/* 카카오로 넘어가는 중 — 눌러도 다시 안 나가게 잠근다 */
.social:disabled {
  cursor: default;
  opacity: 0.6;
}
.social.kakao {
  background: var(--dm-kakao);
}
.social.naver {
  background: var(--dm-naver);
}
.social.google {
  background: var(--dm-surface-white-55);
  border: 1px solid var(--dm-border-violet-45);
}
.social-icon {
  display: block;
  width: 24px;
  height: 24px;
}

/* 206:665 SignupRow */
.signup-row {
  display: flex;
  justify-content: center;
  gap: 6px;
  margin-top: 44px;
  width: 100%;
  font-size: 15px;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
}
.signup-text {
  color: var(--dm-text-muted);
}
.signup-link {
  font-weight: 500;
  color: var(--dm-text-heading);
  text-decoration: underline;
}

@media (max-width: 640px) {
  .column {
    padding: 40px 20px 72px;
  }
  .opt-row {
    flex-direction: column;
    align-items: flex-start;
    gap: 16px;
  }
}
</style>
