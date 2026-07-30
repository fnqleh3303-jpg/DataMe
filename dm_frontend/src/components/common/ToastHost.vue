<!--
  ToastHost = 토스트를 실제로 그려 주는 곳
  App.vue 에 한 번만 붙여 두면 어느 화면에서 show() 를 불러도 여기 뜬다.

  화면 아래 가운데에 쌓이고, 정해진 시간이 지나면 스스로 사라진다.
  (헤더가 위에 붙어 있어서 아래쪽에 뒀다)
-->
<script setup>
import { useToastStore } from '@/stores/toast'

const toast = useToastStore()
</script>

<template>
  <!-- 알림을 읽어 주도록 표시하되, 없을 때는 자리를 차지하지 않는다 -->
  <div class="host" role="status" aria-live="polite">
    <TransitionGroup name="toast">
      <div v-for="item in toast.items" :key="item.id" class="toast">
        <span v-if="item.spinner" class="spinner" aria-hidden="true" />
        <span class="message">{{ item.message }}</span>
        <button type="button" class="close" aria-label="닫기" @click="toast.dismiss(item.id)">
          <svg width="12" height="12" viewBox="0 0 12 12" fill="none" aria-hidden="true">
            <path d="M3 3 L9 9 M9 3 L3 9" stroke="currentColor" stroke-width="1.5" />
          </svg>
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.host {
  position: fixed;
  bottom: 28px;
  left: 0;
  right: 0;
  /* 모달 막(100)보다 위에 떠서 모달 위에서도 보인다 */
  z-index: 120;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  /* 토스트가 없을 때 뒤 화면 클릭을 막지 않도록 */
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: center;
  gap: 10px;
  max-width: min(520px, calc(100vw - 32px));
  padding: 12px 12px 12px 16px;
  border-radius: 999px;
  background: var(--dm-text-heading);
  box-shadow: 0 12px 32px rgba(47, 37, 74, 0.28);
  color: #fff;
  pointer-events: auto;
}

.message {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
}

/* 랜딩 카드의 스피너와 같은 방식 (두 바퀴 돌고 잠깐 멈춤) */
.spinner {
  flex-shrink: 0;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 2px solid rgba(255, 255, 255, 0.28);
  border-top-color: #fff;
  animation: toastSpin 1s linear infinite;
}
@keyframes toastSpin {
  to {
    transform: rotate(1turn);
  }
}

.close {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  cursor: pointer;
  transition: background 0.2s;
}
.close:hover {
  background: rgba(255, 255, 255, 0.3);
}

/* 아래에서 올라오며 나타나고, 옅어지며 사라진다 */
.toast-enter-active,
.toast-leave-active {
  transition:
    opacity 0.24s ease,
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(12px);
}

@media (prefers-reduced-motion: reduce) {
  .spinner {
    animation: none;
  }
  .toast-enter-active,
  .toast-leave-active {
    transition: opacity 0.24s ease;
  }
  .toast-enter-from,
  .toast-leave-to {
    transform: none;
  }
}
</style>
