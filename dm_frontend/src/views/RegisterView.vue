<!--
  회원가입 페이지
  Figma: 206:743 "1-3. 회원가입 (Relationship Prism)"
-->
<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import * as authApi from '@/api/auth'
import { useToastStore } from '@/stores/toast'
import FormField from '@/components/common/FormField.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import { PASSWORD_RULE_TEXT, passwordError } from '@/utils/password'

const router = useRouter()
const toast = useToastStore()

const form = ref({
  name: '',
  nickname: '',
  email: '',
  password: '',
  passwordConfirm: '',
})

// ── 닉네임 중복 검사 (POST /auth/nickname-validation)
// null = 아직 검사 안 함 / true = 사용 가능 / false = 사용 불가
const nicknameOk = ref(null)

async function checkNickname() {
  if (!form.value.nickname) return
  try {
    await authApi.validateNickname(form.value.nickname)
    nicknameOk.value = true
  } catch (error) {
    // 서버 연결 실패(status 0)는 중복이 아니라 "검사를 못 한 것"이다
    if (error.status === 0) {
      toast.show(error.message)
      return
    }
    nicknameOk.value = false
  }
}

// 닉네임을 고치면 검사 결과를 무효로 돌린다
watch(
  () => form.value.nickname,
  () => {
    nicknameOk.value = null
  },
)

/*
  ── 비밀번호 규칙 ────────────────────────────
  안내문은 세 가지 상태로 갈린다.
    · 비어 있을 때  → 규칙을 알려준다
    · 어겼을 때     → 무엇이 모자란지 빨간 글씨로
    · 다 지켰을 때  → 아무것도 띄우지 않는다 (통과했다는 건 조용히)
*/
const passwordMessage = computed(() =>
  form.value.password ? passwordError(form.value.password) : '',
)
const passwordHelper = computed(() =>
  form.value.password ? passwordMessage.value : PASSWORD_RULE_TEXT,
)
const passwordConfirmMessage = computed(() => {
  if (!form.value.passwordConfirm) return ''
  return form.value.password === form.value.passwordConfirm ? '' : '비밀번호가 서로 달라요.'
})

// ── 이메일 인증 (Figma 206:779 VerifyBox — 인증 후에만 보이는 상태)
// codeSent 가 되면 인증번호 입력칸이 나타나고, 확인까지 마치면 emailVerified
const codeSent = ref(false)
const code = ref('')
const emailVerified = ref(false)
const sendingCode = ref(false)

async function requestEmailVerification() {
  if (!form.value.email) {
    toast.show('이메일을 먼저 입력해주세요')
    return
  }
  if (sendingCode.value) return
  sendingCode.value = true
  try {
    await authApi.sendEmailCode(form.value.email)
    codeSent.value = true
    toast.show('인증번호를 보냈어요. 메일함을 확인해주세요')
  } catch (error) {
    toast.show(error.message)
  } finally {
    sendingCode.value = false
  }
}

async function confirmEmailVerification() {
  if (!code.value) {
    toast.show('인증번호를 입력해주세요')
    return
  }
  try {
    await authApi.confirmEmailCode(form.value.email, code.value)
    emailVerified.value = true
    codeSent.value = false
  } catch {
    toast.show('인증번호가 맞지 않아요. 다시 확인해주세요')
  }
}

// 이메일을 고치면 인증을 처음부터 다시 해야 한다
watch(
  () => form.value.email,
  () => {
    emailVerified.value = false
    codeSent.value = false
    code.value = ''
  },
)

// ── 회원가입 (POST /auth/sign-up)
const submitting = ref(false)

async function submit() {
  const { name, nickname, email, password, passwordConfirm } = form.value

  if (!name || !nickname || !email || !password) {
    toast.show('이름, 닉네임, 이메일, 비밀번호를 입력해주세요')
    return
  }
  /*
    닉네임은 고유해야 하므로 중복 확인을 통과해야 가입할 수 있다.
    (검사를 안 했거나 이미 쓰는 닉네임이면 여기서 막힌다)
  */
  if (nicknameOk.value !== true) {
    toast.show(
      nicknameOk.value === false ? '이미 사용 중인 닉네임이에요' : '닉네임 중복 확인을 해주세요',
    )
    return
  }
  if (!emailVerified.value) {
    toast.show('이메일 인증을 먼저 완료해주세요')
    return
  }
  // 비밀번호 규칙 (8자 이상 + 알파벳·숫자·기호)
  const pwError = passwordError(password)
  if (pwError) {
    toast.show(pwError)
    return
  }
  if (password !== passwordConfirm) {
    toast.show('비밀번호가 서로 달라요. 다시 확인해주세요')
    return
  }

  if (submitting.value) return
  submitting.value = true
  try {
    await authApi.signUp({ name, nickname, email, password })
    toast.show('회원가입이 완료됐어요. 로그인해주세요')
    router.push('/login')
  } catch (error) {
    toast.show(error.message)
  } finally {
    submitting.value = false
  }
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

      <!-- 닉네임은 고유값이라 반드시 정해야 하고, 중복 확인을 통과해야 한다 -->
      <FormField
        v-model="form.nickname"
        class="field-gap"
        label="닉네임"
        placeholder="다른 사람과 겹치지 않는 닉네임을 입력하세요"
        :helper="
          nicknameOk === true
            ? '사용할 수 있는 닉네임이에요.'
            : nicknameOk === false
              ? '이미 사용 중인 닉네임이에요. 다른 닉네임을 입력해주세요.'
              : '다른 사람과 겹칠 수 없어요. 중복 확인을 눌러 확인해주세요.'
        "
        :error="nicknameOk === false"
      >
        <template #suffix>
          <BaseButton
            variant="gradient"
            size="sm"
            :disabled="!form.nickname"
            @click="checkNickname"
          >
            중복 확인
          </BaseButton>
        </template>
      </FormField>

      <FormField
        v-model="form.email"
        class="field-gap"
        label="이메일"
        type="email"
        placeholder="이메일을 입력하세요"
        helper="회원가입을 위해 이메일 인증이 필요해요."
      >
        <template #suffix>
          <BaseButton
            variant="gradient"
            size="sm"
            :disabled="emailVerified || sendingCode"
            @click="requestEmailVerification"
          >
            {{ emailVerified ? '인증 완료' : codeSent ? '다시 보내기' : '인증하기' }}
          </BaseButton>
        </template>
      </FormField>

      <!-- 인증번호 입력 (메일 발송 후에만 표시) -->
      <FormField
        v-if="codeSent"
        v-model="code"
        class="field-code"
        label="인증번호"
        placeholder="메일로 받은 인증번호를 입력하세요"
      >
        <template #suffix>
          <BaseButton variant="gradient" size="sm" @click="confirmEmailVerification">
            확인
          </BaseButton>
        </template>
      </FormField>

      <!-- 인증 완료 후에만 표시 -->
      <div v-if="emailVerified" class="verify-box">
        <span class="verify-icon">✓</span>
        <span>이메일 인증이 완료됐어요</span>
      </div>

      <!-- 비어 있을 때만 규칙을 알려주고, 다 지키면 안내문이 사라진다 -->
      <FormField
        v-model="form.password"
        class="field-gap"
        label="비밀번호"
        type="password"
        placeholder="알파벳, 숫자, 기호 포함 8자 이상"
        :helper="passwordHelper"
        :error="!!passwordMessage"
      />

      <FormField
        v-model="form.passwordConfirm"
        class="field-gap"
        label="비밀번호 확인"
        type="password"
        placeholder="비밀번호를 다시 입력하세요"
        :helper="passwordConfirmMessage"
        :error="!!passwordConfirmMessage"
      />

      <BaseButton
        class="submit-btn"
        variant="gradient"
        block
        :disabled="submitting"
        @click="submit"
      >
        {{ submitting ? '가입 중…' : '회원가입' }}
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

/* 인증번호 입력칸 — 이메일 필드 바로 아래 붙는다 */
.field-code {
  margin-top: 9.6px;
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
