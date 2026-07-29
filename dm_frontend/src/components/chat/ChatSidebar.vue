<!--
  ChatSidebar = 나 자신과 대화 화면의 왼쪽 사이드바

  구조: 상단 "대화 목록" 라벨 → 스크롤되는 대화 목록 → 하단 고정 "새 대화하기" 버튼
  대화 데이터 자체는 부모(ChatSelfView)가 들고 있고, 여기는 이벤트만 올린다.
-->
<script setup>
import iconTrash from '@/assets/icons/trash.svg'

defineProps({
  // [{ id, title, date, summary }]
  histories: { type: Array, default: () => [] },
  // 현재 열려 있는 대화 id (없으면 null)
  selectedId: { type: Number, default: null },
})

const emit = defineEmits(['select', 'delete', 'new'])

function onDelete(event, id) {
  // 카드 클릭(대화 열기)과 겹치지 않게 전파를 끊는다
  event.stopPropagation()
  emit('delete', id)
}
</script>

<template>
  <aside class="sidebar">
    <p class="head-label">대화 목록</p>

    <!-- 목록만 스크롤된다 -->
    <div class="list">
      <button
        v-for="h in histories"
        :key="h.id"
        type="button"
        class="item"
        :class="{ active: h.id === selectedId }"
        @click="emit('select', h)"
      >
        <div class="item-top">
          <span class="item-title">{{ h.title }}</span>
          <span class="item-date">{{ h.date }}</span>
        </div>
        <p class="item-summary">{{ h.summary }}</p>
        <span
          class="item-trash"
          role="button"
          :aria-label="`${h.title} 삭제`"
          @click="onDelete($event, h.id)"
        >
          <img :src="iconTrash" alt="" width="24" height="24" />
        </span>
      </button>

      <p v-if="histories.length === 0" class="empty">아직 나눈 대화가 없어요</p>
    </div>

    <!-- 하단 고정 -->
    <div class="foot">
      <button type="button" class="new-btn" @click="emit('new')">새 대화하기</button>
    </div>
  </aside>
</template>

<style scoped>
/* Figma 238:804 — 폭 360, 옅은 보라 보더 */
.sidebar {
  display: flex;
  flex-direction: column;
  width: 360px;
  flex-shrink: 0;
  background: var(--dm-bg);
  border-right: 1px solid var(--dm-border-violet-30);
}

.head-label {
  padding: 18px 20px 14px;
  font-size: 13px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

/* 목록 — 여기만 스크롤 */
.list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 6px 20px 20px;
}

/* 히스토리 카드 (238:1215) */
.item {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
  flex-shrink: 0;
  padding: 16px;
  border: 1px solid var(--dm-border-violet-30);
  border-radius: 16px;
  background: var(--dm-surface-white-50);
  text-align: left;
  font-family: inherit;
  cursor: pointer;
  transition:
    background 0.2s,
    border-color 0.2s;
}
.item:hover {
  background: var(--dm-white-75);
}
/* 지금 열려 있는 대화 */
.item.active {
  border-color: var(--dm-blue-63);
  background: var(--dm-white-75);
}

.item-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
}
.item-title {
  flex: 1 0 0;
  min-width: 0;
  font-size: 14px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}
.item-date {
  font-size: 10px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
}
/* 휴지통 아이콘 자리를 비워둔다 (Figma: 본문 폭 231) */
.item-summary {
  font-size: 12px;
  line-height: 18px;
  color: var(--dm-text-muted);
  padding-right: 36px;
}

/* 휴지통 (238:1220 — 카드 오른쪽, 본문 높이 중앙께) */
.item-trash {
  position: absolute;
  right: 12px;
  top: 32px;
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 6px;
  transition: opacity 0.2s;
}
.item-trash:hover {
  opacity: 0.6;
}
.item-trash img {
  display: block;
}

.empty {
  padding: 24px 4px;
  font-size: 13px;
  color: var(--dm-text-muted);
  text-align: center;
}

/* 하단 고정 새 대화하기 */
.foot {
  flex-shrink: 0;
  padding: 14px 20px 18px;
  border-top: 1px solid var(--dm-border-violet-30);
  background: var(--dm-bg);
}
.new-btn {
  width: 100%;
  height: 45px;
  border: none;
  border-radius: 10px;
  background: var(--dm-gradient-brand);
  font-family: inherit;
  font-size: 14px;
  font-weight: 500;
  color: #fff;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
  transition: filter 0.2s;
}
.new-btn:hover {
  filter: brightness(1.05);
}

/* 좁은 화면: 사이드바가 위로 접힌다 (ChatSelfView 의 세로 배치와 세트) */
@media (max-width: 1000px) {
  .sidebar {
    width: 100%;
    border-right: none;
    border-bottom: 1px solid var(--dm-border-violet-30);
  }
  .list {
    max-height: 280px;
  }
}
</style>
