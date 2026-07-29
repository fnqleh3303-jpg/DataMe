<!--
  FriendMeDetailView = 친구인 나 상세 ('/friend-me')
  Figma: 5-3. 친구인 나 상세 (Relationship Prism) = 235:738

  ⚠️ 시안 값이 1.35배로 확대돼 있어 ÷1.35 한 값으로 옮겼다.
     (Column 810 → 600, 본문 745.2 → 552)

  "종합 프로필과의 차이" 카드의 `종합 35 → 친구 48` 에서
  시안은 `친구 48` 이 항상 강조(14px Bold #6b4da6)돼 있지만,
  요청대로 평소에는 `종합` 과 같은 모습이고 카드에 마우스를 올릴 때만 강조된다.
  글자 굵기가 바뀌어도 줄이 밀리지 않도록 값 칸에 최소 폭을 잡아뒀다.
-->
<script setup>
const summary = {
  label: '친구들과 있을 때의 나',
  lines: ['먼저 나서지는 않지만,', '약속은 끝까지 챙기는 친구'],
}

/*
  ⚠️ 값은 모두 더미다.
  막대 길이는 시안의 px 대신 점수를 그대로 쓴다 — 시안의 '종합' 막대 길이가
  자기 점수와 맞지 않아(35점인데 71%) 값 기준으로 통일했다.
*/
const diffs = [
  {
    key: 'participation',
    label: '대화 참여도',
    all: 35,
    friend: 48,
    note: '친구와 대화할 때 말이 더 많아지는 편이에요.',
  },
  {
    key: 'expression',
    label: '풍부한 표현',
    all: 28,
    friend: 62,
    note: '이미지·영상·이모티콘 사용이 종합 프로필보다 훨씬 높아요.',
  },
  {
    key: 'speed',
    label: '답장 속도',
    all: 43,
    friend: 52,
    note: '친구 대화에서는 평균보다 더 빠르게 답장해요.',
  },
]
</script>

<template>
  <div class="page">
    <div class="column">
      <h1 class="title">친구인 나</h1>

      <section class="summary">
        <p class="summary-label">{{ summary.label }}</p>
        <p class="summary-head">
          <span v-for="line in summary.lines" :key="line" class="summary-line">{{ line }}</span>
        </p>
      </section>

      <h2 class="diff-title">종합 프로필과의 차이</h2>

      <ul class="diffs">
        <li v-for="diff in diffs" :key="diff.key" class="diff">
          <div class="top">
            <span class="diff-label">{{ diff.label }}</span>
            <span class="vals">
              <span class="val">종합 {{ diff.all }}</span>
              <span class="arrow">→</span>
              <!--
                카드에 마우스를 올리면 이 값이 강조된다.
                글자 굵기는 CSS 로 보간되지 않으므로 일반/굵은 두 겹을 겹쳐 두고
                투명도를 교차시켜 부드럽게 바꾼다. (폭은 굵은 쪽에 맞춰져 밀림이 없다)
              -->
              <span class="val friend">
                <span class="plain">친구 {{ diff.friend }}</span>
                <span class="strong" aria-hidden="true">친구 {{ diff.friend }}</span>
              </span>
            </span>
          </div>

          <div class="bars">
            <div class="bar-group">
              <span class="bar-label">종합</span>
              <div class="track">
                <div class="fill all" :style="{ width: `${diff.all}%` }" />
              </div>
            </div>
            <div class="bar-group">
              <span class="bar-label">친구</span>
              <div class="track">
                <div class="fill friend-fill" :style="{ width: `${diff.friend}%` }" />
              </div>
            </div>
          </div>

          <p class="note">{{ diff.note }}</p>
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped>
.page {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

/* 시안 Column 810 ÷ 1.35 = 600 */
.column {
  width: min(600px, 100% - 48px);
  padding: 24px 0 48px;
}

.title {
  margin-top: 24px;
  font-size: 25px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.summary {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 24px;
  padding: 24px;
  border-radius: 16px;
  background: var(--dm-gradient-discovery);
}
.summary-label {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: #fff;
}
.summary-head {
  display: flex;
  flex-direction: column;
  font-size: 20px;
  font-weight: 700;
  color: var(--dm-text-on-brand-faint);
}
.summary-line {
  line-height: 28px;
}

.diff-title {
  margin-top: 24px;
  font-size: 15px;
  font-weight: 700;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.diffs {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin: 16px 0 0;
  padding: 0;
  list-style: none;
}

.diff {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  box-shadow: inset 0 0 0 1px var(--dm-border-violet-40);
  border-radius: 12px;
  background: var(--dm-surface-white-65);
  /* 마우스를 올리면 살짝 커지며 떠오른다 (transform 이라 옆 카드 배치는 그대로) */
  transition:
    transform 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.28s ease;
}
.diff:hover {
  transform: translateY(-2px) scale(1.015);
  background: var(--dm-white-70);
  box-shadow:
    inset 0 0 0 1px var(--dm-border-violet-50),
    var(--dm-shadow-lift);
}

.top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  white-space: nowrap;
}
.diff-label {
  font-size: 14px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-heading);
}

.vals {
  display: flex;
  align-items: center;
  gap: 8px;
}
.val,
.arrow {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
/*
  평소에는 '종합' 과 똑같이 보이고, 카드에 마우스를 올릴 때만 강조된다.
  두 겹을 같은 칸에 겹쳐 두므로 칸 폭은 굵은 쪽 기준으로 잡힌다 → 밀림이 없다.
*/
.val.friend {
  display: grid;
  justify-items: end;
}
.val.friend > span {
  grid-area: 1 / 1;
  transition: opacity 0.28s cubic-bezier(0.22, 1, 0.36, 1);
}
.val.friend .plain {
  opacity: 1;
}
.val.friend .strong {
  opacity: 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--dm-brand-purple);
}
.diff:hover .val.friend .plain {
  opacity: 0;
}
.diff:hover .val.friend .strong {
  opacity: 1;
}

/* 움직임을 줄이는 설정이면 크기는 그대로 두고 색만 바뀐다 */
@media (prefers-reduced-motion: reduce) {
  .diff,
  .val.friend > span {
    transition: none;
  }
  .diff:hover {
    transform: none;
  }
}

.bars {
  display: flex;
  gap: 8px;
}
.bar-group {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.bar-label {
  font-size: 11px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}

.track {
  height: 6px;
  border-radius: 999px;
  background: var(--dm-surface-violet-15);
  overflow: hidden;
}
.fill {
  height: 6px;
  border-radius: 999px;
}
/* 종합은 연한 단색, 친구는 브랜드 그라데이션 (시안 그대로) */
.fill.all {
  background: var(--dm-brand-violet);
  opacity: 0.7;
}
.fill.friend-fill {
  background: var(--dm-gradient-brand);
}

.note {
  font-size: 13px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
}
</style>
