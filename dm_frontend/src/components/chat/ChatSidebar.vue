<!--
  ChatSidebar = 나 자신과 대화 화면의 왼쪽 사이드바
  Figma: 238:804 (빈 상태) / 238:1110 (이전 대화)

  위쪽 토글(새 대화 / 이전 대화)과 이전 대화 목록을 담당한다.
  대화 데이터 자체는 부모(ChatSelfView)가 들고 있고, 여기는 이벤트만 올린다.
-->
<script setup>
import iconTrash from '@/assets/icons/trash.svg'

defineProps({
  // 'new' | 'history'
  activeTab: { type: String, required: true },
  // [{ id, title, date, summary }]
  histories: { type: Array, default: () => [] },
})

const emit = defineEmits(['change-tab', 'select', 'delete'])

function onDelete(event, id) {
  // 카드 클릭(대화 열기)과 겹치지 않게 전파를 끊는다
  event.stopPropagation()
  emit('delete', id)
}
</script>

<template>
  <aside class="sidebar">
    <!-- 토글 (238:888) -->
    <div class="head">
      <div class="toggle">
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'new' }"
          @click="emit('change-tab', 'new')"
        >
          새 대화
        </button>
        <button
          type="button"
          class="tab"
          :class="{ active: activeTab === 'history' }"
          @click="emit('change-tab', 'history')"
        >
          이전 대화
        </button>
      </div>
    </div>

    <!-- 이전 대화 목록 (238:1207) -->
    <div class="list">
      <template v-if="activeTab === 'history'">
        <button
          v-for="h in histories"
          :key="h.id"
          type="button"
          class="item"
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

        <p v-if="histories.length === 0" class="empty">저장된 대화가 없어요</p>
      </template>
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

.head {
  padding: 18px 20px 14px;
}

/* 토글 (h45, p3, radius 10) */
.toggle {
  display: flex;
  gap: 4px;
  height: 45px;
  padding: 3px;
  border-radius: 10px;
  background: var(--dm-surface-violet-12);
  border: 1px solid var(--dm-border-violet-30);
}
.tab {
  flex: 1 0 0;
  min-width: 0;
  height: 39px;
  border: none;
  border-radius: 7px;
  background: transparent;
  font-size: 12px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  cursor: pointer;
  white-space: nowrap;
}
.tab.active {
  background: var(--dm-gradient-brand);
  color: #fff;
  font-weight: 500;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
}

/* 목록 */
.list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 20px;
}

/* 히스토리 카드 (238:1215) */
.item {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
  padding: 16px;
  border: 1px solid var(--dm-border-violet-30);
  border-radius: 16px;
  background: var(--dm-surface-white-50);
  text-align: left;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.2s;
}
.item:hover {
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
