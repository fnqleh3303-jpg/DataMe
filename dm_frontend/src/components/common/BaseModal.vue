<!--
  BaseModal = 현재 화면 위에 가운데로 뜨는 상자

  8-3 · 8-4 · 8-5 · 8-7 처럼 시안에서 Modal 로 그려진 화면들이 공유한다.
  페이지를 옮기지 않고 뒤 배경을 반투명 막으로 덮은 채 그 위에 띄운다.
    · Teleport to="body" — 부모 카드의 transform·overflow 에 잘리지 않게 한다
    · 닫기: X 버튼 / Esc / 막 클릭 (상자 안을 눌러도 닫히지 않는다)
    · 열려 있는 동안 뒤 페이지 스크롤을 멈춘다
    · 열릴 때 포커스를 상자로 옮긴다

  머리 부분은 title 만 주면 알아서 그리고, 더 꾸미고 싶으면 head 슬롯을 쓴다.
  (슬롯에는 aria-labelledby 로 연결할 titleId 를 넘겨준다)
-->
<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  // 상자 폭(px) — 시안 Modal 폭을 그대로 넣는다
  width: { type: Number, default: 680 },
  // head 슬롯을 쓰지 않을 때 쓰이는 제목
  title: { type: String, default: '' },
})

const emit = defineEmits(['close'])

const titleId = useId()
const boxRef = ref(null)

/*
  열려 있는 동안 뒤 페이지가 스크롤되지 않게 막는다.

  잠금은 파일 하나에서 세어서 관리한다. 상자마다 "열기 전 값"을 따로 기억하면,
  두 개가 겹쳐 열렸다 닫힐 때 나중에 열린 쪽이 'hidden' 을 원래 값으로 기억해
  스크롤이 영구히 잠긴다. 그래서 0 → 1 일 때만 잠그고 다시 0 이 될 때만 되돌린다.
*/
let lockCount = 0
let savedOverflow = ''

function lockScroll() {
  if (lockCount === 0) {
    savedOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
  }
  lockCount += 1
}
function unlockScroll() {
  lockCount = Math.max(0, lockCount - 1)
  if (lockCount === 0) document.body.style.overflow = savedOverflow
}

// 이 상자가 잠금을 쥐고 있는지 (같은 상태로 두 번 세지 않도록)
let holdsLock = false

watch(
  () => props.open,
  async (open) => {
    if (open && !holdsLock) {
      lockScroll()
      holdsLock = true
      await nextTick()
      /*
        안에 data-autofocus 가 붙은 요소(검색창 같은 것)가 있으면 거기로,
        없으면 상자 자체로 포커스를 옮긴다.
      */
      const target = boxRef.value?.querySelector('[data-autofocus]')
      ;(target ?? boxRef.value)?.focus()
    } else if (!open && holdsLock) {
      unlockScroll()
      holdsLock = false
    }
  },
)

function onKeydown(event) {
  if (event.key === 'Escape' && props.open) emit('close')
}
onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  if (holdsLock) {
    unlockScroll()
    holdsLock = false
  }
})
</script>

<template>
  <Teleport to="body">
    <Transition name="pop">
      <!-- 막을 직접 눌렀을 때만 닫는다 -->
      <div v-if="open" class="backdrop" @click.self="emit('close')">
        <div
          ref="boxRef"
          class="modal"
          :style="{ '--modal-w': `${width}px` }"
          role="dialog"
          aria-modal="true"
          :aria-labelledby="titleId"
          tabindex="-1"
        >
          <header class="head">
            <slot name="head" :title-id="titleId">
              <h2 :id="titleId" class="title">{{ title }}</h2>
            </slot>
            <button
              type="button"
              class="close"
              aria-label="닫기"
              title="닫기"
              @click="emit('close')"
            >
              <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
                <path d="M4 4 L12 12 M12 4 L4 12" stroke="currentColor" stroke-width="1.6" />
              </svg>
            </button>
          </header>

          <slot />
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
/* 뒤 화면이 계속 보이도록 반투명 막만 덮는다 */
.backdrop {
  position: fixed;
  inset: 0;
  z-index: 100;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(47, 37, 74, 0.32);
  backdrop-filter: blur(2px);
}

.modal {
  display: flex;
  flex-direction: column;
  gap: 16px;
  width: min(var(--modal-w), 100%);
  max-height: calc(100vh - 48px);
  overflow-y: auto;
  padding: 24px;
  border-radius: 16px;
  background: var(--dm-bg);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-45),
    0 24px 60px rgba(47, 37, 74, 0.28);
}
.modal:focus {
  outline: none;
}

.head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
/* head 슬롯 내용이 남는 자리를 다 쓰고, 닫기 버튼이 오른쪽에 붙는다 */
.head > :not(.close) {
  flex: 1;
  min-width: 0;
}
.title {
  font-size: 18px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

/* 시안 Close (#f2f2f2) */
.close {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: var(--dm-surface-violet-12);
  color: var(--dm-text-muted);
  cursor: pointer;
  transition:
    background 0.2s,
    color 0.2s;
}
.close:hover {
  background: var(--dm-surface-violet-18);
  color: var(--dm-brand-purple);
}

/* 막은 흐려지고 상자는 살짝 커지며 올라온다 */
.pop-enter-active,
.pop-leave-active {
  transition: opacity 0.24s ease;
}
.pop-enter-from,
.pop-leave-to {
  opacity: 0;
}
.pop-enter-active .modal,
.pop-leave-active .modal {
  transition: transform 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}
.pop-enter-from .modal,
.pop-leave-to .modal {
  transform: translateY(10px) scale(0.98);
}

@media (prefers-reduced-motion: reduce) {
  .pop-enter-active .modal,
  .pop-leave-active .modal {
    transition: none;
  }
  .pop-enter-from .modal,
  .pop-leave-to .modal {
    transform: none;
  }
}
</style>
