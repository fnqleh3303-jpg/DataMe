<!--
  PublicConvoList = 친구 공개 대화 목록
  Figma: 8-3. 친구 공개 대화 목록 (Relationship Prism) — 원본(흑백) 107:2331

  ⚠️ 시안의 안쪽 구조는 읽지 못했다 (Figma MCP 호출 한도).
     기록에 남은 재료만 옮겼다.
       · 프레임 1200×1000 안의 Modal 640×579 (가운데 x=280)
       · 글: 대화 설명 3줄(#333333), "💬 📊 👀"(항목 아이콘),
              "방금 · 10분 전 · 1시간 전"(#999999 시각)
       · 색: ConvoItem 선 #f7f7f7 /
              IconCircle #d9f5e5 · #dee8ff · #e3d9ff · #ffebd9
     제목·간격은 내 구성이다.

  ⚠️ 8-3 은 시안에서 Modal(닫기 버튼 있는 팝업)이지만, 여기서는 8-2 옆에 놓이는
     박스라 닫기 버튼을 뺐다.

  ⚠️ 여기에는 고르는 게 없다. 어느 대화를 보여줄지는 왼쪽 프로필의 관계 버튼이
     정하고, 이 박스는 받은 목록을 그대로 다 보여준다.
-->
<script setup>
import { useReactionStore } from '@/stores/reactions'
import { subjectParticle } from '@/utils/korean'

defineProps({
  name: { type: String, required: true },
  // [{ id, icon, tone, kind, title, desc, time, likes, dislikes }]
  convos: { type: Array, required: true },
  // 왼쪽 프로필에서 고른 관계 이름 (종합이면 빈 값)
  viewLabel: { type: String, default: '' },
  // 누구의 프로필에서 본 대화인지 (대화 id 가 사람마다 겹쳐서 구분이 필요하다)
  scope: { type: String, required: true },
})

defineEmits(['open'])

/*
  좋아요·싫어요 개수는 여기서 누르지 않고 보여주기만 한다.
  (누르는 건 대화를 열었을 때 = PublicConvoDetail)
  상세에서 누르면 스토어를 통해 이 개수도 함께 바뀐다.
*/
const reactions = useReactionStore()
</script>

<template>
  <section class="panel">
    <header class="head">
      <div class="titles">
        <h2 class="title">공개 대화</h2>
        <!-- 왼쪽에서 관계를 고르면 그 관계로 공개한 대화만 남는다 -->
        <span v-if="viewLabel" class="view-tag">{{ viewLabel }}</span>
        <p class="count">● {{ convos.length }}개 공개 중</p>
      </div>
      <!-- 이름에 받침이 있으면 "이", 없으면 "가" (홍길동가 → 홍길동이) -->
      <p class="lead">
        {{ name }}{{ subjectParticle(name) }} {{ viewLabel ? `${viewLabel} 관계로 ` : '' }}공개한
        대화만 볼 수 있어요.
      </p>
    </header>

    <!-- 누르면 8-4. 공개 대화 상세가 가운데 모달로 뜬다 (페이지는 그대로) -->
    <ul v-if="convos.length" class="items">
      <li v-for="convo in convos" :key="convo.id">
        <button
          type="button"
          class="item"
          :aria-label="`${convo.title} 대화 보기`"
          @click="$emit('open', convo)"
        >
          <span class="icon" :class="convo.tone" aria-hidden="true">{{ convo.icon }}</span>
          <span class="body">
            <span class="row">
              <span class="item-title">{{ convo.title }}</span>
              <span class="time">{{ convo.time }}</span>
            </span>
            <span class="desc">{{ convo.desc }}</span>
            <span class="bottom">
              <!-- 좋아요 · 싫어요 개수 (내가 누른 쪽은 진해진다) -->
              <span class="counts">
                <span
                  class="count-item"
                  :class="{ on: reactions.reactionOf(scope, convo).picked === 'like' }"
                >
                  👍 {{ reactions.reactionOf(scope, convo).likes }}
                </span>
                <span
                  class="count-item"
                  :class="{ on: reactions.reactionOf(scope, convo).picked === 'dislike' }"
                >
                  👎 {{ reactions.reactionOf(scope, convo).dislikes }}
                </span>
              </span>

              <span class="more" aria-hidden="true">
                대화 보기
                <svg width="12" height="12" viewBox="0 0 12 12" fill="none">
                  <path d="M4 2.5 L7.5 6 L4 9.5" stroke="currentColor" stroke-width="1.3" />
                </svg>
              </span>
            </span>
          </span>
        </button>
      </li>
    </ul>
    <p v-else class="empty">
      {{
        viewLabel ? `${viewLabel} 관계로 공개한 대화가 아직 없어요.` : '공개된 대화가 아직 없어요.'
      }}
    </p>
  </section>
</template>

<style scoped>
.panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 24px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 16px;
  background: var(--dm-surface-white-65);
}

.head {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.titles {
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.title {
  font-size: 18px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
/* 지금 보고 있는 관계 표시 */
.view-tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--dm-surface-violet-18);
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-brand-purple);
  white-space: nowrap;
}
.count {
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-spring-green-40);
}
.lead {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.items {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 시안 ConvoItem — 마우스를 올리면 다른 화면들처럼 살짝 커지며 떠오른다 */
.item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  width: 100%;
  padding: 14px;
  border: none;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-35);
  border-radius: 12px;
  background: var(--dm-surface-white-50);
  text-align: left;
  cursor: pointer;
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.item:hover {
  transform: translateY(-2px) scale(1.015);
  background: var(--dm-white-70);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}

/* 시안 IconCircle — 파스텔 원 안에 이모지 */
.icon {
  flex-shrink: 0;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  font-size: 16px;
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

.body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}
.item-title {
  min-width: 0;
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.time {
  flex-shrink: 0;
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
}
.desc {
  font-size: 13px;
  line-height: 20px;
  color: var(--dm-text-muted);
}

/* 개수와 "대화 보기" 를 한 줄에 좌우로 */
.bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 4px;
}

/* ── 좋아요 · 싫어요 개수 (보여주기만) ────────── */
.counts {
  display: flex;
  gap: 6px;
}
.count-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--dm-surface-violet-10);
  font-size: 11px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  transition:
    background 0.2s ease,
    color 0.2s ease;
}
/* 내가 누른 쪽 */
.count-item.on {
  background: var(--dm-surface-violet-18);
  color: var(--dm-brand-purple);
}

/* 평소에는 연하고, 줄에 마우스를 올리면 진해지며 화살표가 밀린다 */
.more {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-placeholder);
  transition: color 0.28s ease;
}
.more svg {
  transition: transform 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}
.item:hover .more {
  color: var(--dm-brand-purple);
}
.item:hover .more svg {
  transform: translateX(2px);
}

.empty {
  padding: 24px 0;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}

@media (prefers-reduced-motion: reduce) {
  .item,
  .more,
  .more svg {
    transition: none;
  }
  .item:hover {
    transform: none;
  }
  .item:hover .more svg {
    transform: none;
  }
}
</style>
