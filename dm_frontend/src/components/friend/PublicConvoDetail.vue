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
import BaseModal from '@/components/common/BaseModal.vue'
import RelationBadge from '@/components/friend/RelationBadge.vue'
import { subjectParticle } from '@/utils/korean'

defineProps({
  // null 이면 닫힌 상태
  convo: { type: Object, default: null },
  name: { type: String, required: true },
  relation: { type: String, required: true },
})

defineEmits(['close'])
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
