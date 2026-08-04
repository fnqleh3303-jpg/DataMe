<!--
  SettingsModal = 헤더 톱니바퀴를 누르면 가운데에 뜨는 설정 창
  Figma: 288:1386 (11-1. 알림) / 289:1153 (11-2. 계정과 개인정보)

  내용이 많지 않아 페이지 대신 BaseModal(배경 클릭/Esc 로 닫힘)로 띄운다.
  왼쪽에서 섹션을 고르고 오른쪽에 해당 설정이 나온다.
-->
<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import * as authApi from '@/api/auth'
import * as userApi from '@/api/user'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import BaseModal from '@/components/common/BaseModal.vue'
import BaseToggle from '@/components/common/BaseToggle.vue'
import ConfirmModal from '@/components/common/ConfirmModal.vue'
import FormField from '@/components/common/FormField.vue'
import BaseButton from '@/components/common/BaseButton.vue'

const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

defineProps({
  open: { type: Boolean, default: false },
})
const emit = defineEmits(['close'])

// 왼쪽 메뉴 (288:1418)
const sections = [
  { key: 'notifications', label: '알림' },
  { key: 'account', label: '계정과 개인정보' },
]
const activeSection = ref('notifications')

// ── 알림 설정 (288:1428 — 시안은 전부 켜진 상태)
// '알림 권한 허용'은 마스터 스위치 — 끄면 아래 항목을 잠근다
// TODO: 설정 저장/불러오기 API 연결
const masterOn = ref(true)
const notifSettings = ref([
  { key: 'analysis', label: '분석 완료 알림', on: true },
  { key: 'friendChat', label: '친구와의 채팅 알림', on: true },
  { key: 'profileVisit', label: '프로필 방문 알림', on: true },
])

// ── 계정과 개인정보 (289:1193 — danger = 회원 탈퇴 빨간 글씨)
const accountItems = [
  { key: 'edit', label: '개인정보 수정' },
  { key: 'password', label: '비밀번호 변경' },
  { key: 'privacy', label: '개인정보 처리방침' },
  { key: 'terms', label: '서비스 이용약관' },
  { key: 'withdraw', label: '회원 탈퇴', danger: true },
]

// 계정 섹션 안에서 무엇을 보여줄지 — 'list'(목록) | 'password'(비밀번호 변경 폼)
const accountView = ref('list')

function onAccountItem(item) {
  if (item.key === 'edit') {
    // 개인정보 수정은 페이지로 — 모달을 닫고 이동한다
    emit('close')
    router.push('/settings/profile')
    return
  }
  if (item.key === 'password') {
    accountView.value = 'password'
    return
  }
  if (item.key === 'withdraw') {
    withdrawOpen.value = true
    return
  }
  // TODO: 나머지 항목 페이지가 생기면 연결 (개인정보 처리방침, 이용약관)
}

// ── 회원 탈퇴 (DELETE /users/me) — 되돌릴 수 없어 확인 모달을 한 번 거친다
const withdrawOpen = ref(false)
const withdrawing = ref(false)

async function confirmWithdraw() {
  if (withdrawing.value) return
  withdrawing.value = true
  try {
    await userApi.deleteMe()
    withdrawOpen.value = false
    emit('close')
    // 계정이 사라졌으니 이 브라우저의 로그인 흔적도 정리하고 랜딩으로
    await auth.logout()
    toast.show('탈퇴가 완료됐어요. 그동안 이용해주셔서 감사해요')
    router.push('/')
  } catch (error) {
    toast.show(error.message)
  } finally {
    withdrawing.value = false
  }
}

// ── 비밀번호 변경 (PATCH /auth/password-resets)
const pwForm = ref({ current: '', next: '', confirm: '' })
const changing = ref(false)

function resetPwForm() {
  pwForm.value = { current: '', next: '', confirm: '' }
  accountView.value = 'list'
}

async function submitPasswordChange() {
  const { current, next, confirm } = pwForm.value
  if (!current || !next) {
    toast.show('현재 비밀번호와 새 비밀번호를 입력해주세요')
    return
  }
  if (next !== confirm) {
    toast.show('새 비밀번호가 서로 달라요. 다시 확인해주세요')
    return
  }
  if (changing.value) return
  changing.value = true
  try {
    await authApi.changePassword(current, next)
    toast.show('비밀번호를 바꿨어요')
    resetPwForm()
  } catch (error) {
    // 대부분 현재 비밀번호가 틀린 경우다
    toast.show(error.status === 400 || error.status === 401 ? '현재 비밀번호가 맞지 않아요' : error.message)
  } finally {
    changing.value = false
  }
}
</script>

<template>
  <BaseModal :open="open" :width="820" title="설정" @close="emit('close')">
    <div class="settings-body">
      <!-- 섹션 메뉴 (288:1418) -->
      <aside class="side">
        <button
          v-for="s in sections"
          :key="s.key"
          type="button"
          class="menu-item"
          :class="{ active: activeSection === s.key }"
          @click="activeSection = s.key"
        >
          {{ s.label }}
        </button>
      </aside>

      <!-- 콘텐츠 (288:1423) -->
      <section class="content">
        <template v-if="activeSection === 'notifications'">
          <h3 class="content-title">알림</h3>
          <div class="list">
            <!-- 마스터 스위치: 끄면 아래 항목이 전부 잠긴다 -->
            <div class="row">
              <span class="row-label">알림 권한 허용</span>
              <BaseToggle v-model="masterOn" />
            </div>
            <div
              v-for="item in notifSettings"
              :key="item.key"
              class="row"
              :class="{ locked: !masterOn }"
            >
              <span class="row-label">{{ item.label }}</span>
              <BaseToggle v-model="item.on" :disabled="!masterOn" />
            </div>
          </div>
        </template>

        <!-- 계정과 개인정보 (289:1190) -->
        <template v-else>
          <h3 class="content-title">계정과 개인정보</h3>

          <div v-if="accountView === 'list'" class="acc-list">
            <button
              v-for="item in accountItems"
              :key="item.key"
              type="button"
              class="acc-item"
              :class="{ danger: item.danger }"
              @click="onAccountItem(item)"
            >
              {{ item.label }}
            </button>
          </div>

          <!-- 비밀번호 변경 폼 -->
          <div v-else class="pw-form">
            <FormField
              v-model="pwForm.current"
              label="현재 비밀번호"
              type="password"
              placeholder="지금 쓰는 비밀번호를 입력하세요"
            />
            <FormField
              v-model="pwForm.next"
              label="새 비밀번호"
              type="password"
              placeholder="영문, 숫자, 특수문자 포함 8자 이상"
            />
            <FormField
              v-model="pwForm.confirm"
              label="새 비밀번호 확인"
              type="password"
              placeholder="새 비밀번호를 다시 입력하세요"
            />
            <div class="pw-actions">
              <button type="button" class="pw-back" @click="resetPwForm">돌아가기</button>
              <BaseButton
                variant="gradient"
                :disabled="changing"
                class="pw-submit"
                @click="submitPasswordChange"
              >
                {{ changing ? '변경 중…' : '변경하기' }}
              </BaseButton>
            </div>
          </div>
        </template>
      </section>
    </div>

    <!-- 회원 탈퇴 확인 -->
    <ConfirmModal
      :open="withdrawOpen"
      title="정말 탈퇴하시겠어요?"
      message="계정과 분석 데이터가 모두 삭제돼요."
      note="이 작업은 되돌릴 수 없어요."
      :confirm-label="withdrawing ? '탈퇴 중…' : '탈퇴하기'"
      danger
      @confirm="confirmWithdraw"
      @cancel="withdrawOpen = false"
    />
  </BaseModal>
</template>

<style scoped>
.settings-body {
  display: flex;
  gap: 20px;
  min-height: 440px;
}

/* 섹션 메뉴 (288:1418 — 시안 폭 192 그대로) */
.side {
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 192px;
  flex-shrink: 0;
}
.menu-item {
  width: 100%;
  padding: 10px 16px;
  border: none;
  border-radius: 8px;
  background: var(--dm-surface-white-65);
  font-family: inherit;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: left;
  cursor: pointer;
  transition: background 0.2s;
}
.menu-item:hover {
  background: var(--dm-white-75);
}
.menu-item.active {
  background: var(--dm-gradient-brand);
  color: #fff;
}

/* 오른쪽 콘텐츠 (288:1423) */
.content {
  flex: 1;
  min-width: 0;
  padding: 24px;
  border-radius: 12px;
  background: var(--dm-surface-white-65);
}
.content-title {
  font-size: 18px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

/* 알림 설정 행 (288:1434 — h50, 보라 구분선) */
.list {
  margin-top: 20px;
}
.row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  height: 50px;
  border-top: 1px solid var(--dm-border-violet-40);
}
.row-label {
  flex: 1 0 0;
  min-width: 0;
  font-size: 14px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  transition: opacity 0.2s;
}
/* 마스터가 꺼져 잠긴 행 */
.row.locked .row-label {
  opacity: 0.45;
}

/* 계정과 개인정보 항목 (289:1196 — h50, radius 12) */
.acc-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: 20px;
  width: 100%;
}
.acc-item {
  display: flex;
  align-items: center;
  width: 100%;
  height: 50px;
  padding: 0 16px;
  border: none;
  border-radius: 12px;
  background: transparent;
  font-family: inherit;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  text-align: left;
  cursor: pointer;
  transition: background 0.2s;
}
.acc-item:hover {
  background: var(--dm-surface-violet-12);
}
/* 회원 탈퇴 (289:1204 — 빨간 글씨, 시안 #c2554b) */
.acc-item.danger {
  font-weight: 400;
  color: #c2554b;
}

/* 비밀번호 변경 폼 */
.pw-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-top: 20px;
}
.pw-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 4px;
}
.pw-back {
  padding: 8px 14px;
  border: none;
  background: transparent;
  font-family: inherit;
  font-size: 14px;
  color: var(--dm-text-muted);
  cursor: pointer;
}
.pw-back:hover {
  color: var(--dm-brand-purple);
}
.pw-submit {
  padding-left: 24px;
  padding-right: 24px;
}

@media (max-width: 560px) {
  .settings-body {
    flex-direction: column;
  }
  .side {
    flex-direction: row;
    width: 100%;
  }
}
</style>
