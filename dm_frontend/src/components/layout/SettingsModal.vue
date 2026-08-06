<!--
  SettingsModal = 헤더 톱니바퀴를 누르면 가운데에 뜨는 설정 창
  Figma: 288:1386 (11-1. 알림) / 289:1153 (11-2. 계정과 개인정보)

  내용이 많지 않아 페이지 대신 BaseModal(배경 클릭/Esc 로 닫힘)로 띄운다.
  왼쪽에서 섹션을 고르고 오른쪽에 해당 설정이 나온다.
-->
<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import * as userApi from '@/api/user'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import BaseModal from '@/components/common/BaseModal.vue'
import BaseToggle from '@/components/common/BaseToggle.vue'
import ConfirmModal from '@/components/common/ConfirmModal.vue'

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

/*
  ── 계정과 개인정보 (289:1193 — danger = 회원 탈퇴 빨간 글씨)
  ⚠️ "비밀번호 변경" 항목은 없앴다. 개인정보 수정(11-3) 화면에 같은 기능이
     이미 있어서 두 곳에서 따로 관리하면 규칙이 어긋난다.
*/
const accountItems = [
  { key: 'edit', label: '개인정보 수정' },
  { key: 'privacy', label: '개인정보 처리방침' },
  { key: 'terms', label: '서비스 이용약관' },
  { key: 'withdraw', label: '회원 탈퇴', danger: true },
]

function onAccountItem(item) {
  if (item.key === 'edit') {
    // 개인정보 수정은 페이지로 — 모달을 닫고 이동한다 (비밀번호 변경도 그 화면에 있다)
    emit('close')
    router.push('/settings/profile')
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

// 탈퇴하면 사라지는 것들 — 확인 모달에서 그대로 보여준다
const WITHDRAW_LOSSES = [
  '관계별 프로필과 대화 분석 결과',
  '공개해 둔 대화와 주고받은 공개 요청',
  '내 AI · 친구 AI 와 나눈 대화',
  '팔로우·팔로워 목록',
]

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

          <div class="acc-list">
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
        </template>
      </section>
    </div>

    <!--
      회원 탈퇴 확인 — 되돌릴 수 없는 일이라 무엇이 지워지는지 항목으로 알린다.
      (지워지는 범위를 모른 채 누르는 게 가장 위험하다)
    -->
    <ConfirmModal
      :open="withdrawOpen"
      :width="420"
      title="정말 탈퇴하시겠어요?"
      message="탈퇴하면 아래 데이터가 모두 지워지고, 복구할 수 없어요."
      note="같은 이메일로 다시 가입해도 지워진 데이터는 돌아오지 않아요."
      :confirm-label="withdrawing ? '탈퇴 중…' : '탈퇴하기'"
      danger
      @confirm="confirmWithdraw"
      @cancel="withdrawOpen = false"
    >
      <ul class="loss-list">
        <li v-for="loss in WITHDRAW_LOSSES" :key="loss">{{ loss }}</li>
      </ul>
    </ConfirmModal>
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

/* 탈퇴 확인 모달 — 사라지는 것들 */
.loss-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 0;
  padding: 12px 14px;
  border-radius: 10px;
  background: rgba(194, 85, 75, 0.07);
  list-style: none;
}
.loss-list li {
  display: flex;
  gap: 8px;
  font-size: 13px;
  line-height: 1.5;
  color: var(--dm-text-heading);
  word-break: keep-all;
}
.loss-list li::before {
  content: '·';
  flex-shrink: 0;
  color: #c2554b;
}
</style>
