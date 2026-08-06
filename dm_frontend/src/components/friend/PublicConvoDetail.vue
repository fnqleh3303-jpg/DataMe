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
import { subjectParticle, withParticle } from '@/utils/korean'

const props = defineProps({
  // null 이면 닫힌 상태
  convo: { type: Object, default: null },
  name: { type: String, required: true },
  relation: { type: String, required: true },
  /*
    AI 답변 쪽에 붙는 이름. 내 화면에서는 "내 AI" 처럼 넘긴다.
    안 넘기면 주인 이름으로 "민주의 AI" 가 된다.
  */
  aiLabel: { type: String, default: '' },
})

defineEmits(['close'])

// 이 대화는 주인의 AI 와 찾아간 사람 사이의 것이다 (주인 본인은 글을 쓰지 않는다)
const aiName = computed(() => props.aiLabel || `${props.name}의 AI`)

// '민주와 나눈 대화' — 익명이면 서버가 이미 '누군가'로 가려서 준다
const visitorPhrase = computed(() => {
  const visitor = props.convo?.visitor
  return visitor ? `${visitor}${withParticle(visitor)} 나눈 대화` : props.name
})

// 대화를 어느 관계로 나눴는지는 대화 자신이 알고 있다 (없으면 지금 보고 있는 관계)
const badgeRelation = computed(() => props.convo?.relationName || props.relation)
</script>

<template>
  <BaseModal :open="!!convo" :width="680" @close="$emit('close')">
    <template v-if="convo" #head="{ titleId }">
      <div class="head-in">
        <span class="icon" :class="convo.tone" aria-hidden="true">{{ convo.icon }}</span>
        <div class="titles">
          <h2 :id="titleId" class="title">{{ convo.title }}</h2>
          <p class="sub">
            <span>{{ visitorPhrase }}</span>
            <RelationBadge :relation="badgeRelation" />
            <span v-if="convo.time" class="time">{{ convo.time }}</span>
          </p>
        </div>
      </div>
    </template>

    <template v-if="convo">
      <p v-if="convo.desc" class="summary">{{ convo.desc }}</p>

      <!--
        시안 ChatBody (#f7f7f7) — AI 답변은 어두운 말풍선 + 흰 글자였다.
        메시지는 목록 응답에 없어서 이 상자를 열 때 따로 받아온다.
      -->
      <div class="chat">
        <p v-if="convo.loadingMessages" class="chat-note">대화를 불러오는 중이에요…</p>
        <p v-else-if="convo.messagesError" class="chat-note error">{{ convo.messagesError }}</p>
        <p v-else-if="!convo.messages?.length" class="chat-note">보여줄 대화가 없어요.</p>
        <template v-else>
          <div
            v-for="(msg, index) in convo.messages"
            :key="index"
            class="line"
            :class="{ mine: msg.me }"
          >
            <span class="who">{{ msg.me ? aiName : convo.visitor }}</span>
            <span class="bubble">{{ msg.text }}</span>
            <span class="at">{{ msg.at }}</span>
          </div>
        </template>
      </div>

      <footer class="foot">
        <ul v-if="convo.tags.length" class="tags">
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
  /* 대화가 길어도 상자가 화면을 넘지 않게 안에서 굴린다 */
  max-height: 340px;
  overflow-y: auto;
  padding: 16px;
  border-radius: 12px;
  background: var(--dm-surface-violet-8);
}
/* 불러오는 중 · 실패 · 빈 대화 안내 */
.chat-note {
  padding: 12px 0;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}
.chat-note.error {
  color: var(--dm-red-62);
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
