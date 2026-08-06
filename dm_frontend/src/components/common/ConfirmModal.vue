<!--
  ConfirmModal = "정말 하시겠어요?" 를 묻는 작은 상자

  되돌릴 수 없는 일(삭제 등) 앞에 한 번 세워 둔다.
  껍데기(Teleport · Esc · 막 클릭 · 스크롤 잠금 · 포커스)는 BaseModal 이 맡는다.

  무엇이 지워지는지 항목으로 알려야 하면 기본 슬롯에 넣는다 (설명과 덧말 사이).

  Esc 나 막을 누르면 취소로 본다. (실수로 지워지지 않게 기본은 항상 취소)
  danger 를 주면 실행 버튼이 붉은색이 된다.
-->
<script setup>
import BaseModal from '@/components/common/BaseModal.vue'

defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, required: true },
  // 제목 아래 설명 (한 문장)
  message: { type: String, default: '' },
  // 되돌릴 수 없다는 걸 알리는 짧은 덧말
  note: { type: String, default: '' },
  confirmLabel: { type: String, default: '삭제' },
  cancelLabel: { type: String, default: '취소' },
  // 실행 버튼을 붉게 (지우기처럼 위험한 일)
  danger: { type: Boolean, default: false },
  // 상자 폭 — 알릴 내용이 많으면 넓힌다
  width: { type: Number, default: 380 },
})

defineEmits(['confirm', 'cancel'])
</script>

<template>
  <BaseModal :open="open" :width="width" :title="title" @close="$emit('cancel')">
    <p v-if="message" class="message">{{ message }}</p>
    <!-- 무엇이 지워지는지 항목으로 알려야 할 때 (회원 탈퇴 등) -->
    <slot />
    <p v-if="note" class="note">{{ note }}</p>

    <div class="actions">
      <button type="button" class="btn cancel" @click="$emit('cancel')">
        {{ cancelLabel }}
      </button>
      <button type="button" class="btn confirm" :class="{ danger }" @click="$emit('confirm')">
        {{ confirmLabel }}
      </button>
    </div>
  </BaseModal>
</template>

<style scoped>
.message {
  font-size: 14px;
  line-height: 21px;
  color: var(--dm-text-heading);
}
.note {
  font-size: 12px;
  line-height: 18px;
  color: var(--dm-text-muted);
}

/* 취소가 왼쪽, 실행이 오른쪽 (실수로 실행을 먼저 누르지 않게) */
.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 4px;
}
.btn {
  padding: 10px 18px;
  border: none;
  border-radius: 10px;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  line-height: var(--dm-lh-tight);
  cursor: pointer;
  transition:
    background 0.2s ease,
    box-shadow 0.2s ease,
    color 0.2s ease,
    transform 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}
.btn:active {
  transform: scale(0.98);
}

.cancel {
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-45);
  background: var(--dm-surface-white-60);
  color: var(--dm-text-heading);
}
.cancel:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
}

.confirm {
  background: var(--dm-gradient-brand);
  color: #fff;
}
.confirm:hover {
  filter: brightness(1.07);
}
/* 지우기처럼 되돌릴 수 없는 일 */
.confirm.danger {
  background: var(--dm-red-62);
}
.confirm.danger:hover {
  filter: brightness(1.08);
}

@media (prefers-reduced-motion: reduce) {
  .btn {
    transition:
      background 0.2s ease,
      box-shadow 0.2s ease,
      color 0.2s ease;
  }
  .btn:active {
    transform: none;
  }
}
</style>
