<!--
  개인정보 수정 페이지
  Figma: 289:1220 "11-2-a. 개인정보 수정" — 요소 구성만 참고했고
  색·크기는 현재 서비스 톤(토큰·컴포넌트)을 따른다.

  설정 모달(계정과 개인정보 > 개인정보 수정)에서 들어온다.

  백엔드 연결 (user-controller)
    · GET   /users/me — 프로필 사진·이름·닉네임 불러오기
    · PATCH /users/me — 닉네임·프로필 사진 저장 (이름은 API 가 안 받아 읽기 전용)
  시안의 "비밀번호 변경" 구역은 PATCH /auth/password-resets 로 연결했다.
  (API 가 현재 비밀번호를 요구해서 시안에 없던 현재 비밀번호 칸을 추가했다)
-->
<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import * as userApi from '@/api/user'
import * as authApi from '@/api/auth'
import { useToastStore } from '@/stores/toast'
import FormField from '@/components/common/FormField.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import avatarDefault from '@/assets/icons/avatar-default.svg'
import { PASSWORD_RULE_TEXT, passwordError } from '@/utils/password'

const router = useRouter()
const toast = useToastStore()

// ── 내 정보 불러오기 (GET /users/me)
const loading = ref(true)
const me = ref({ userImageUrl: '', name: '', nickname: '' })

const form = ref({
  nickname: '',
  currentPassword: '',
  newPassword: '',
  newPasswordConfirm: '',
})

onMounted(async () => {
  try {
    me.value = await userApi.getMyInfo()
    form.value.nickname = me.value.nickname ?? ''
  } catch (error) {
    // 로그인이 풀린 상태(401)면 로그인 화면으로 돌려보낸다
    if (error.status === 401) {
      toast.show('로그인이 필요해요')
      router.push('/login?redirect=/settings/profile')
      return
    }
    toast.show(error.message)
  } finally {
    loading.value = false
  }
})

// ── 프로필 사진 (사진 변경 / 되돌리기)
const fileInput = ref(null)
const newImageFile = ref(null)
// 새로 고른 파일의 미리보기 주소 (안 골랐으면 서버 사진 → 없으면 기본 이미지)
const previewUrl = ref('')

/*
  저장을 누를 때 서버 사진을 지울지 (DELETE /users/me/image).

  ⚠️ 누르는 즉시 지우지 않는다. 이 화면은 닉네임·비밀번호까지 모두
     "저장" 을 눌러야 반영되는데, 사진만 바로 사라지면 저장을 누르지 않고
     나가도 되돌릴 수 없다. 그래서 표시만 해 두고 저장할 때 함께 보낸다.
  새 사진을 고르는 것과는 동시에 성립하지 않아 한쪽을 켜면 다른 쪽을 끈다.
*/
const removeImage = ref(false)

// 서버에 지울 사진이 있는지 (없으면 삭제 버튼을 보여줄 이유가 없다)
const hasServerImage = computed(() => !!me.value.userImageUrl)

const avatarSrc = computed(() => {
  if (previewUrl.value) return previewUrl.value
  // 지우기로 표시했으면 저장 뒤 모습(기본 이미지)을 미리 보여준다
  if (removeImage.value) return avatarDefault
  return me.value.userImageUrl || avatarDefault
})

function onPickImage(event) {
  const file = event.target.files?.[0]
  if (!file) return
  if (!file.type.startsWith('image/')) {
    toast.show('이미지 파일만 올릴 수 있어요')
    return
  }
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  newImageFile.value = file
  previewUrl.value = URL.createObjectURL(file)
  // 새로 고른 사진이 있으면 지울 이유가 없다
  removeImage.value = false
}

/** 새로 고른 사진 취소 (지금 서버에 저장된 사진으로 되돌린다) */
function resetImage() {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  newImageFile.value = null
  previewUrl.value = ''
  removeImage.value = false
  if (fileInput.value) fileInput.value.value = ''
}

/** 사진 삭제 표시 / 표시 해제 */
function toggleRemoveImage() {
  if (removeImage.value) {
    removeImage.value = false
    return
  }
  // 고르던 사진이 있으면 비우고 "지우기" 로 바꾼다
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  newImageFile.value = null
  previewUrl.value = ''
  if (fileInput.value) fileInput.value.value = ''
  removeImage.value = true
}

// ── 닉네임 중복 확인 (auth/nickname-validation 재사용)
const nicknameOk = ref(null) // null = 검사 안 함 / true / false
const nicknameChanged = computed(() => form.value.nickname !== (me.value.nickname ?? ''))

async function checkNickname() {
  if (!form.value.nickname) return
  try {
    await authApi.validateNickname(form.value.nickname)
    nicknameOk.value = true
  } catch (error) {
    if (error.status === 0) {
      toast.show(error.message)
      return
    }
    nicknameOk.value = false
  }
}

watch(
  () => form.value.nickname,
  () => {
    nicknameOk.value = null
  },
)

/*
  ── 비밀번호 규칙 ────────────────────────────
  회원가입과 같은 규칙(8자 이상 + 알파벳·숫자·기호)을 쓰고,
  안내문이 뜨는 방식도 같다.
    · 비어 있을 때 → 규칙 안내 / 어겼을 때 → 빨간 글씨 / 다 지켰을 때 → 아무것도 없음
*/
const newPasswordMessage = computed(() =>
  form.value.newPassword ? passwordError(form.value.newPassword) : '',
)
const newPasswordHelper = computed(() =>
  form.value.newPassword ? newPasswordMessage.value : PASSWORD_RULE_TEXT,
)
const newPasswordConfirmMessage = computed(() => {
  if (!form.value.newPasswordConfirm) return ''
  return form.value.newPassword === form.value.newPasswordConfirm
    ? ''
    : '새 비밀번호가 서로 달라요.'
})

// ── 저장 (PATCH /users/me + 비밀번호를 채웠으면 PATCH /auth/password-resets)
const saving = ref(false)

async function save() {
  const { nickname, currentPassword, newPassword, newPasswordConfirm } = form.value

  if (!nickname) {
    toast.show('닉네임을 입력해주세요')
    return
  }
  if (nicknameChanged.value && nicknameOk.value !== true) {
    toast.show('닉네임 중복 확인을 해주세요')
    return
  }

  // 비밀번호 구역은 하나라도 채웠을 때만 함께 저장한다
  const wantsPasswordChange = currentPassword || newPassword || newPasswordConfirm
  if (wantsPasswordChange) {
    if (!currentPassword || !newPassword) {
      toast.show('현재 비밀번호와 새 비밀번호를 입력해주세요')
      return
    }
    // 새 비밀번호도 가입과 같은 규칙을 지켜야 한다
    const pwError = passwordError(newPassword)
    if (pwError) {
      toast.show(pwError)
      return
    }
    if (newPassword !== newPasswordConfirm) {
      toast.show('새 비밀번호가 서로 달라요. 다시 확인해주세요')
      return
    }
  }

  if (saving.value) return
  saving.value = true
  try {
    await userApi.updateMyInfo(nickname, newImageFile.value ?? undefined)
    /*
      사진 삭제는 따로 있는 엔드포인트라 저장 뒤에 이어서 보낸다.
      닉네임 저장이 먼저다 — 그게 실패하면 사진은 그대로 남는 편이 낫다.
    */
    if (removeImage.value) {
      await userApi.deleteMyImage()
    }
    if (wantsPasswordChange) {
      await authApi.changePassword(currentPassword, newPassword)
    }

    toast.show('저장했어요')
    // 저장된 값 기준으로 화면을 새로 맞춘다
    me.value = await userApi.getMyInfo()
    form.value.nickname = me.value.nickname ?? ''
    form.value.currentPassword = ''
    form.value.newPassword = ''
    form.value.newPasswordConfirm = ''
    resetImage()
    nicknameOk.value = null
  } catch (error) {
    toast.show(
      error.status === 400 || error.status === 401
        ? '현재 비밀번호가 맞는지 확인해주세요'
        : error.message,
    )
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="column">
      <!-- 시안 상단 바 — 뒤로가기 + 제목 -->
      <div class="head">
        <button type="button" class="back-btn" aria-label="뒤로 가기" @click="router.back()">
          ‹
        </button>
        <h1 class="title">개인정보 수정</h1>
      </div>

      <div v-if="loading" class="loading">불러오는 중…</div>

      <template v-else>
        <!-- 프로필 사진 -->
        <section class="card">
          <p class="section-label">프로필 사진</p>
          <div class="avatar-row">
            <img :src="avatarSrc" alt="프로필 사진" class="avatar" />
            <div class="avatar-actions">
              <BaseButton variant="gradient" size="sm" @click="fileInput?.click()">
                사진 변경
              </BaseButton>
              <button v-if="newImageFile" type="button" class="avatar-reset" @click="resetImage">
                고른 사진 취소
              </button>
              <!--
                서버에 사진이 있을 때만 지울 수 있다.
                누르면 바로 지우지 않고 표시만 해 두었다가 저장할 때 함께 보낸다.
              -->
              <button
                v-else-if="hasServerImage"
                type="button"
                class="avatar-reset"
                :class="{ marked: removeImage }"
                @click="toggleRemoveImage"
              >
                {{ removeImage ? '삭제 취소' : '사진 삭제' }}
              </button>
              <!-- 아직 안 지워졌다는 걸 알려준다 (저장을 안 누르고 나가면 그대로 남는다) -->
              <span v-if="removeImage" class="avatar-note">저장을 누르면 지워져요</span>
            </div>
            <input
              ref="fileInput"
              type="file"
              accept="image/*"
              class="file-input"
              @change="onPickImage"
            />
          </div>
        </section>

        <!-- 이름·닉네임 -->
        <section class="card">
          <!-- 이름은 수정 API 가 받지 않아 보여주기만 한다 -->
          <p class="section-label">이름</p>
          <p class="readonly-value">{{ me.name || '-' }}</p>

          <FormField
            v-model="form.nickname"
            class="field-gap"
            label="닉네임"
            placeholder="닉네임을 입력하세요"
            :helper="
              nicknameOk === true
                ? '사용할 수 있는 닉네임이에요.'
                : nicknameOk === false
                  ? '이미 사용 중인 닉네임이에요.'
                  : ''
            "
          >
            <template #suffix>
              <BaseButton
                variant="gradient"
                size="sm"
                :disabled="!form.nickname || !nicknameChanged"
                @click="checkNickname"
              >
                중복 확인
              </BaseButton>
            </template>
          </FormField>
        </section>

        <!-- 비밀번호 변경 (시안 구역 + API 가 요구하는 현재 비밀번호 추가) -->
        <section class="card">
          <p class="section-title">비밀번호 변경</p>
          <p class="section-desc">바꾸지 않으려면 비워두세요.</p>

          <FormField
            v-model="form.currentPassword"
            class="field-gap"
            label="현재 비밀번호"
            type="password"
            placeholder="지금 쓰는 비밀번호를 입력하세요"
          />
          <FormField
            v-model="form.newPassword"
            class="field-gap"
            label="새 비밀번호"
            type="password"
            placeholder="알파벳, 숫자, 기호 포함 8자 이상"
            :helper="newPasswordHelper"
            :error="!!newPasswordMessage"
          />
          <FormField
            v-model="form.newPasswordConfirm"
            class="field-gap"
            label="새 비밀번호 확인"
            type="password"
            placeholder="비밀번호를 다시 입력하세요"
            :helper="newPasswordConfirmMessage"
            :error="!!newPasswordConfirmMessage"
          />
        </section>

        <BaseButton class="save-btn" variant="gradient" block :disabled="saving" @click="save">
          {{ saving ? '저장 중…' : '저장하기' }}
        </BaseButton>
      </template>
    </div>
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

.column {
  display: flex;
  flex-direction: column;
  width: 560px;
  max-width: 100%;
  padding: 32px 0 72px;
}

/* 상단 바 (시안: ‹ 개인정보 수정) */
.head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.back-btn {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 24px;
  line-height: 1;
  color: var(--dm-text-heading);
  cursor: pointer;
  transition: background 0.2s;
}
.back-btn:hover {
  background: var(--dm-surface-violet-12);
}
.title {
  font-size: 20px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.loading {
  margin-top: 40px;
  font-size: 14px;
  color: var(--dm-text-muted);
  text-align: center;
}

/* 구역 카드 — 현재 서비스 톤 */
.card {
  display: flex;
  flex-direction: column;
  margin-top: 20px;
  padding: 24px 28px;
  border-radius: 16px;
  background: var(--dm-surface-white-65);
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
}

.section-label {
  font-size: 15.6px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.section-title {
  font-size: 16px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.section-desc {
  margin-top: 6px;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 프로필 사진 행 */
.avatar-row {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-top: 12px;
}
.avatar {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  object-fit: cover;
  background: var(--dm-surface-violet-8);
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
}
.avatar-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.avatar-reset {
  padding: 0;
  border: none;
  background: transparent;
  font-family: inherit;
  font-size: 13px;
  color: var(--dm-text-muted);
  text-decoration: underline;
  cursor: pointer;
}
.avatar-reset:hover {
  color: var(--dm-brand-purple);
}
/* 지우기로 표시해 둔 상태 — 저장을 눌러야 실제로 지워진다 */
.avatar-reset.marked {
  color: var(--dm-red-62);
  font-weight: 500;
}
.avatar-note {
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
  white-space: nowrap;
}
.file-input {
  display: none;
}

/* 읽기 전용 값 (이름) */
.readonly-value {
  display: flex;
  align-items: center;
  height: 48px;
  margin-top: 9.6px;
  padding: 0 19.2px;
  border-radius: var(--dm-radius-lg);
  background: var(--dm-surface-violet-8);
  font-size: 16.8px;
  color: var(--dm-text-muted);
}

.field-gap {
  margin-top: 16px;
}

.save-btn {
  margin-top: 28px;
}

@media (max-width: 640px) {
  .column {
    padding: 32px 20px 72px;
  }
}
</style>
