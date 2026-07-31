<!--
  PublicConvoDetail = 친구와 공개 대화 · 상세 조회 (가운데 뜨는 모달)
  Figma: 8-4. 친구와 공개 대화 · 상세 조회 (Relationship Prism) — 원본(흑백) 107:2453

  시안에서도 이 화면은 Modal 이다. (프레임 1200×1200 안에 Modal 680×568, 가운데 x=260)
  모달 껍데기(Teleport · Esc · 스크롤 잠금 · 포커스)는 BaseModal 이 맡는다.

  ⚠️ 시안의 안쪽 구조는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료만 옮겼다.
       · Modal 680×568
       · 색: Msg #111111(내 말풍선, 흰 글자) / ChatBody #f7f7f7 /
              요약 글 #333333 / 시각 #999999 / Close #f2f2f2 / Tag 선 #e3e3e3
     말풍선 배치·간격은 내 구성이다.
-->
<script setup>
import { computed } from 'vue'
import BaseModal from '@/components/common/BaseModal.vue'
import RelationBadge from '@/components/friend/RelationBadge.vue'
import { useReactionStore } from '@/stores/reactions'
import { subjectParticle } from '@/utils/korean'

const props = defineProps({
  // null 이면 닫힌 상태
  convo: { type: Object, default: null },
  name: { type: String, required: true },
  relation: { type: String, required: true },
  // 누구의 프로필에서 본 대화인지 (대화 id 가 사람마다 겹쳐서 구분이 필요하다)
  scope: { type: String, required: true },
})

defineEmits(['close'])

/*
  좋아요 · 싫어요 — 여기서 누른다.
  스토어에 담기므로 모달을 닫으면 뒤 목록의 개수에도 바로 반영된다.
  둘 중 하나만 켜지고, 같은 것을 다시 누르면 취소된다.
*/
const reactions = useReactionStore()
const reaction = computed(() =>
  props.convo
    ? reactions.reactionOf(props.scope, props.convo)
    : { picked: null, likes: 0, dislikes: 0 },
)
</script>

<template>
  <BaseModal :open="!!convo" :width="680" @close="$emit('close')">
    <template v-if="convo" #head="{ titleId }">
      <div class="head-in">
        <span class="icon" :class="convo.tone" aria-hidden="true">{{ convo.icon }}</span>
        <div class="titles">
          <h2 :id="titleId" class="title">{{ convo.title }}</h2>
          <p class="sub">
            <span>{{ name }}</span>
            <RelationBadge :relation="relation" />
            <span class="time">{{ convo.time }}</span>
          </p>
        </div>
      </div>
    </template>

    <template v-if="convo">
      <p class="summary">{{ convo.desc }}</p>

      <!-- 시안 ChatBody (#f7f7f7) — 내 말은 어두운 말풍선 + 흰 글자였다 -->
      <div class="chat">
        <div
          v-for="(msg, index) in convo.messages"
          :key="index"
          class="line"
          :class="{ mine: msg.me }"
        >
          <span class="who">{{ msg.me ? '나' : name }}</span>
          <span class="bubble">{{ msg.text }}</span>
          <span class="at">{{ msg.at }}</span>
        </div>
      </div>

      <!-- 좋아요 · 싫어요 (하나만 켜지고, 다시 누르면 취소) -->
      <div class="reactions">
        <button
          type="button"
          class="react like"
          :class="{ on: reaction.picked === 'like' }"
          :aria-pressed="reaction.picked === 'like'"
          @click="reactions.toggle(scope, convo, 'like')"
        >
          <span class="react-icon" aria-hidden="true">👍</span>
          좋아요
          <span class="react-count">{{ reaction.likes }}</span>
        </button>

        <button
          type="button"
          class="react dislike"
          :class="{ on: reaction.picked === 'dislike' }"
          :aria-pressed="reaction.picked === 'dislike'"
          @click="reactions.toggle(scope, convo, 'dislike')"
        >
          <span class="react-icon" aria-hidden="true">👎</span>
          싫어요
          <span class="react-count">{{ reaction.dislikes }}</span>
        </button>
      </div>

      <footer class="foot">
        <ul class="tags">
          <li v-for="tag in convo.tags" :key="tag" class="tag">#{{ tag }}</li>
        </ul>
        <!-- 이름에 받침이 있으면 "이", 없으면 "가" -->
        <p class="note">
          공개 범위는 {{ name }}{{ subjectParticle(name) }} 정해요. 언제든 바뀔 수 있어요.
        </p>
      </footer>
    </template>
  </BaseModal>
</template>

<style scoped>
.head-in {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  min-width: 0;
}
.icon {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  font-size: 18px;
  line-height: 1;
}
.icon.mint {
  background: var(--dm-spring-green-77-30);
}
.icon.blue {
  background: var(--dm-blue-81-22);
}
.icon.violet {
  background: var(--dm-surface-violet-18);
}
.icon.warm {
  background: var(--dm-red-82-25);
}

.titles {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.title {
  font-size: 18px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.sub {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.time {
  color: var(--dm-text-placeholder);
}

.summary {
  padding: 14px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-heading);
}

/* ── 대화 ─────────────────────────────────── */
.chat {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  border-radius: 12px;
  background: var(--dm-surface-violet-8);
}
.line {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-width: 78%;
  align-self: flex-start;
}
.line.mine {
  align-self: flex-end;
  align-items: flex-end;
}
.who {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
.bubble {
  padding: 10px 14px;
  border-radius: 14px 14px 14px 4px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  background: var(--dm-white-85);
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-heading);
}
/* 내 말풍선은 시안에서 검정 + 흰 글자 → 브랜드 그라데이션 */
.line.mine .bubble {
  border-radius: 14px 14px 4px 14px;
  box-shadow: none;
  background: var(--dm-gradient-brand);
  color: #fff;
}
.at {
  font-size: 10px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}

/* ── 좋아요 · 싫어요 ───────────────────────── */
.reactions {
  display: flex;
  gap: 8px;
}
.react {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 9px 14px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 999px;
  background: var(--dm-surface-white-60);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  cursor: pointer;
  transition:
    background 0.2s ease,
    box-shadow 0.2s ease,
    color 0.2s ease,
    transform 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}
.react:hover {
  background: var(--dm-white-90);
  color: var(--dm-brand-purple);
}
.react:active {
  transform: scale(0.97);
}

/* 누른 쪽만 채워진다 — 좋아요는 보라, 싫어요는 코랄 */
.react.like.on {
  box-shadow: inset 0 0 0 1px var(--dm-brand-purple);
  background: var(--dm-surface-violet-18);
  color: var(--dm-brand-purple);
}
.react.dislike.on {
  box-shadow: inset 0 0 0 1px var(--dm-brand-coral);
  background: var(--dm-red-82-25);
  color: var(--dm-red-62);
}

.react-icon {
  font-size: 14px;
  line-height: 1;
}
/* 개수는 살짝 진하게 */
.react-count {
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

@media (prefers-reduced-motion: reduce) {
  .react {
    transition:
      background 0.2s ease,
      box-shadow 0.2s ease,
      color 0.2s ease;
  }
  .react:active {
    transform: none;
  }
}

/* ── 발 ───────────────────────────────────── */
.foot {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.tag {
  padding: 4px 10px;
  box-shadow: inset 0 0 0 1px var(--dm-border-grey);
  border-radius: 999px;
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
}
.note {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}
</style>
