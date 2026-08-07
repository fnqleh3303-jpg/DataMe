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
import { ref, watch } from 'vue'
import { subjectParticle } from '@/utils/korean'

const props = defineProps({
  name: { type: String, required: true },
  // [{ id, icon, tone, title, desc, time }]
  convos: { type: Array, required: true },
  // 왼쪽 프로필에서 고른 관계 이름 (종합이면 빈 값)
  viewLabel: { type: String, default: '' },
  // 목록을 받아오는 중인지 / 못 받아왔으면 그 사유
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  /*
    내 목록일 때만 true — 항목마다 공개를 내리는 버튼이 붙는다.
    (남의 공개 대화는 내릴 수 없다. 서버도 403 으로 막는다)
  */
  deletable: { type: Boolean, default: false },
})

const emit = defineEmits(['open', 'remove'])

/*
  공개 취소는 되돌릴 수 없어서 한 번 더 묻는다.
  창을 띄우는 대신 그 줄에서 "내릴까요? 취소 / 내리기" 로 바꿔 물어본다.
  (목록 위에 모달이 겹치면 어느 대화를 내리는지 알기 어렵다)
*/
const askingId = ref(null)

function ask(convo) {
  askingId.value = askingId.value === convo.id ? null : convo.id
}

function confirmRemove(convo) {
  askingId.value = null
  emit('remove', convo)
}

// 목록이 바뀌면(내려갔거나 다른 사람 화면으로 옮겼거나) 묻던 것을 닫는다
watch(
  () => props.convos,
  () => {
    askingId.value = null
  },
)
</script>

<template>
  <section class="panel">
    <header class="head">
      <div class="titles">
        <h2 class="title">공개 대화</h2>
        <!-- 왼쪽에서 관계를 고르면 그 관계로 공개한 대화만 남는다 -->
        <span v-if="viewLabel" class="view-tag">{{ viewLabel }}</span>
        <p v-if="!loading && !error" class="count">● {{ convos.length }}개 공개 중</p>
      </div>
      <!-- 이름에 받침이 있으면 "이", 없으면 "가" (홍길동가 → 홍길동이) -->
      <p class="lead">
        {{ name }}{{ subjectParticle(name) }} {{ viewLabel ? `${viewLabel} 관계로 ` : '' }}공개한
        대화만 볼 수 있어요.
      </p>
    </header>

    <p v-if="loading" class="empty">공개 대화를 불러오는 중이에요…</p>
    <p v-else-if="error" class="empty error">{{ error }}</p>

    <!-- 누르면 8-4. 공개 대화 상세가 가운데 모달로 뜬다 (페이지는 그대로) -->
    <ul v-else-if="convos.length" class="items">
      <li v-for="convo in convos" :key="convo.id" class="row-wrap" :class="{ deletable }">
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
              <span v-if="convo.time" class="time">{{ convo.time }}</span>
            </span>
            <span class="desc">{{ convo.desc }}</span>
            <span class="more" aria-hidden="true">
              대화 보기
              <svg width="12" height="12" viewBox="0 0 12 12" fill="none">
                <path d="M4 2.5 L7.5 6 L4 9.5" stroke="currentColor" stroke-width="1.3" />
              </svg>
            </span>
          </span>
        </button>

        <!-- 내 목록일 때만: 공개 내리기 (한 번 더 물어본다) -->
        <template v-if="deletable">
          <div v-if="askingId === convo.id" class="confirm">
            <span class="confirm-text">공개를 내리면 다시 되돌릴 수 없어요.</span>
            <button type="button" class="confirm-btn ghost" @click="askingId = null">그대로</button>
            <button type="button" class="confirm-btn danger" @click="confirmRemove(convo)">
              내리기
            </button>
          </div>
          <button
            v-else
            type="button"
            class="remove"
            :aria-label="`${convo.title} 공개 내리기`"
            title="공개 내리기"
            @click="ask(convo)"
          >
            ✕
          </button>
        </template>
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

/*
  한 줄 = 대화 카드 + (내 목록이면) 공개 내리기 버튼.
  버튼은 카드 위 오른쪽에 겹쳐 놓는다. 카드 안에 넣으면 대화 열기 버튼 안의
  버튼이 되어 눌리는 곳이 겹친다.
*/
.row-wrap {
  position: relative;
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
/*
  제목과 시각을 붙여 놓는다.

  ⚠️ 예전에는 space-between 이라 시각이 줄 맨 오른쪽으로 밀렸는데,
     그 자리가 카드 오른쪽 위의 공개 내리기(✕) 버튼과 정확히 겹쳤다.
     시각을 제목 바로 옆에 두면 오른쪽 위가 비어 ✕ 와 부딪히지 않는다.
*/
.row {
  display: flex;
  align-items: baseline;
  gap: 8px;
}
/*
  ✕ 가 뜨는 목록에서는 긴 제목·시각이 그 밑으로 파고들지 않게 자리를 비워 둔다.
  ✕ 는 22px 이고 카드 오른쪽에서 10px 떨어져 있어, 카드 안쪽 여백(14px)을
  감안하면 이 줄을 18px 만큼 침범한다. 30px 을 비워 12px 이 남게 뒀다.
*/
.row-wrap.deletable .row {
  padding-right: 30px;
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

/* ── 공개 내리기 (내 목록에서만) ───────────── */
/* 카드 오른쪽 위에 겹쳐 두고, 줄에 마우스를 올렸을 때만 진하게 보인다 */
.remove {
  position: absolute;
  top: 10px;
  right: 10px;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border: none;
  border-radius: 50%;
  background: transparent;
  font-family: inherit;
  font-size: 12px;
  line-height: 1;
  color: var(--dm-text-muted);
  opacity: 0;
  cursor: pointer;
  transition:
    opacity 0.2s,
    background 0.2s,
    color 0.2s;
}
.row-wrap:hover .remove,
.remove:focus-visible {
  opacity: 1;
}
.remove:hover {
  background: var(--dm-white-90);
  color: var(--dm-red-62);
}

/* 되돌릴 수 없는 일이라 한 번 더 묻는다 (그 줄 위에 겹쳐 뜬다) */
.confirm {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding: 0 14px;
  border-radius: 12px;
  background: var(--dm-white-90);
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-50);
}
.confirm-text {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
  word-break: keep-all;
}
.confirm-btn {
  flex-shrink: 0;
  padding: 7px 13px;
  border: none;
  border-radius: var(--dm-radius-pill);
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  line-height: var(--dm-lh-tight);
  cursor: pointer;
  transition:
    background 0.2s,
    filter 0.2s;
}
.confirm-btn.ghost {
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-45);
  background: transparent;
  color: var(--dm-text-heading);
}
.confirm-btn.ghost:hover {
  background: var(--dm-surface-white-60);
}
.confirm-btn.danger {
  background: var(--dm-red-62);
  color: #fff;
}
.confirm-btn.danger:hover {
  filter: brightness(1.08);
}

.empty {
  padding: 24px 0;
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  text-align: center;
}
.empty.error {
  color: var(--dm-red-62);
}

@media (prefers-reduced-motion: reduce) {
  .item,
  .more,
  .more svg,
  .remove {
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
