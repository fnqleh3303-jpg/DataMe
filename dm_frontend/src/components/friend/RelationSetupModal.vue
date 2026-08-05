<!--
  RelationSetupModal = 친구와 대화 (관계 설정) — 가운데 뜨는 모달
  Figma: 8-5. 친구와 대화 (관계 설정) (Relationship Prism) — 원본(흑백) 107:3196

  메시지 전송 버튼을 누르면 대화 전에 관계를 먼저 정하는 상자다.

  ⚠️ 시안의 안쪽 구조는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료만 옮겼다.
       · 프레임 1200×900, Column 520×645 (가운데 x=340) → 모달 폭 520 은 시안 값
       · 글: "예: 대학교 때부터 친한 친구" (#9c9c9c 입력 힌트)
       · 색: Textarea #f6f6f6 / Chip #f3f3f3 · #f1f1f1 /
              배지 친구 #eef7f0·#39724a, 연인 #fde9f0·#9d3b63
     관계 항목 구성과 간격은 내 구성이다. 관계 목록은 프로필 화면(5-1)의
     탭과 같은 다섯 가지로 맞췄다.

  고른 값은 대화 생성 API(POST /persona-chats)로 넘어간다.
    · 메모를 적으면 그게 관계 설명이 되고(직접 입력), 안 적으면 고른 칩이 관계 설명이다
    · 익명으로 시작하면 상대에게 내 이름이 보이지 않는다
-->
<script setup>
import { ref, watch } from 'vue'
import BaseModal from '@/components/common/BaseModal.vue'
import BaseCheckbox from '@/components/common/BaseCheckbox.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  name: { type: String, required: true },
  // 지금 등록된 관계 (없으면 아무것도 안 고른 상태)
  relation: { type: String, default: '' },
  // 대화를 만드는 중이면 버튼을 잠근다
  starting: { type: Boolean, default: false },
})

const emit = defineEmits(['close', 'start'])

// 5-1 내 프로필의 관계 탭과 같은 다섯 가지
const relations = ['친구', '연인', '가족', '동료', '기타']

const picked = ref(props.relation)
const note = ref('')
const anonymous = ref(false)

// 다시 열 때마다 처음 상태로 되돌린다
watch(
  () => props.open,
  (open) => {
    if (open) {
      picked.value = props.relation
      note.value = ''
      anonymous.value = false
    }
  },
)

function start() {
  /*
    API 는 관계 설명 하나(relationName)만 받는다.
    메모를 적었으면 그게 더 구체적이라 관계 설명으로 쓰고 직접 입력으로 표시한다.
  */
  const custom = note.value.trim()
  emit('start', {
    relationName: custom || picked.value,
    isCustom: !!custom,
    isAnonymous: anonymous.value,
  })
}
</script>

<template>
  <BaseModal :open="open" :width="520" :title="`${name}와 대화하기`" @close="emit('close')">
    <p class="lead">관계를 알려주면 AI가 그 관계에 맞는 말투로 대화해요.</p>

    <fieldset class="field">
      <legend class="label">관계</legend>
      <div class="chips">
        <button
          v-for="item in relations"
          :key="item"
          type="button"
          class="chip"
          :class="[
            { on: picked === item },
            item === '친구' ? 'mint' : item === '연인' ? 'coral' : '',
          ]"
          :aria-pressed="picked === item"
          @click="picked = item"
        >
          {{ item }}
        </button>
      </div>
    </fieldset>

    <div class="field">
      <label class="label" for="relation-note">관계 메모 <span class="optional">선택</span></label>
      <!-- 시안 Textarea (#f6f6f6) + 힌트 글 그대로 -->
      <textarea
        id="relation-note"
        v-model="note"
        class="textarea"
        rows="3"
        maxlength="80"
        placeholder="예: 대학교 때부터 친한 친구"
      />
      <p class="counter">{{ note.length }} / 80</p>
    </div>

    <div class="field">
      <BaseCheckbox v-model="anonymous">익명으로 대화하기</BaseCheckbox>
    </div>

    <!--
      메모는 AI 가 말투를 고를 때 참고하는 값이라 상대에게 보이지는 않지만
      "나만 본다"고 하면 오해라, 어디에 쓰이는지 그대로 알려준다.
    -->
    <p class="note">
      적어둔 관계는 AI 가 말투를 고를 때만 참고해요.
      {{ anonymous ? `${name}에게는 익명으로 보여요.` : `${name}에게는 내 닉네임이 보여요.` }}
    </p>

    <footer class="foot">
      <button type="button" class="btn ghost" @click="emit('close')">취소</button>
      <button type="button" class="btn primary" :disabled="!picked || starting" @click="start">
        {{ starting ? '시작하는 중…' : '대화 시작하기' }}
      </button>
    </footer>
  </BaseModal>
</template>

<style scoped>
.lead {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-muted);
}

.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  border: none;
}
.label {
  padding: 0;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.optional {
  font-weight: 400;
  color: var(--dm-text-placeholder);
}

/* 시안 Chip (#f3f3f3) — 고른 것만 관계 색으로 채운다 */
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.chip {
  padding: 8px 14px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 999px;
  background: var(--dm-surface-white-50);
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition:
    background 0.24s ease,
    color 0.24s ease,
    box-shadow 0.24s ease;
}
.chip:hover:not(.on) {
  color: var(--dm-brand-purple);
}
.chip.on {
  box-shadow: none;
  background: var(--dm-surface-violet-18);
  color: var(--dm-brand-purple);
}
/* 시안 배지 색을 그대로 쓴다 (친구 = 민트, 연인 = 코랄) */
.chip.on.mint {
  background: var(--dm-spring-green-77-30);
  color: var(--dm-spring-green-40);
}
.chip.on.coral {
  background: var(--dm-red-82-30);
  color: var(--dm-red-62);
}

/* 시안 Textarea (#f6f6f6) */
.textarea {
  width: 100%;
  padding: 12px 14px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-45);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
  font-family: inherit;
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-heading);
  resize: vertical;
  transition: box-shadow 0.2s ease;
}
.textarea::placeholder {
  color: var(--dm-text-placeholder);
}
.textarea:focus {
  outline: none;
  box-shadow: inset 0 0 0 1px var(--dm-brand-purple);
}
.counter {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
  text-align: right;
}

.note {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}

.foot {
  display: flex;
  gap: 8px;
}
.btn {
  flex: 1;
  padding: 12px 16px;
  border: none;
  border-radius: 10px;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  white-space: nowrap;
  cursor: pointer;
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    filter 0.24s ease,
    background 0.24s ease;
}
.btn.ghost {
  flex: 0 0 96px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-45);
  background: var(--dm-surface-white-60);
  color: var(--dm-text-heading);
}
.btn.ghost:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
}
.btn.primary {
  background: var(--dm-gradient-brand);
  color: #fff;
}
.btn.primary:hover:not(:disabled) {
  transform: translateY(-1px);
  filter: brightness(0.95) saturate(1.1);
}
.btn.primary:disabled {
  background: var(--dm-surface-violet-15);
  color: var(--dm-text-placeholder);
  cursor: not-allowed;
}
.btn:active:not(:disabled) {
  transform: scale(0.98);
}

@media (prefers-reduced-motion: reduce) {
  .btn,
  .chip,
  .textarea {
    transition: none;
  }
  .btn:hover,
  .btn:active {
    transform: none;
  }
}
</style>
