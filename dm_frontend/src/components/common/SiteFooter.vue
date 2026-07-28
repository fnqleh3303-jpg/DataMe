<!--
  SiteFooter = "데이터 보호 원칙" 공용 푸터
  Figma 201:666 (회원가입) / 198:1200 (메인) — 두 화면이 완전히 동일해서 부품으로 뽑았다.
-->
<script setup>
const principles = [
  {
    icon: '◎',
    tone: 'blue',
    title: '분석 범위 확인',
    desc: '업로드 전 분석에 포함될 대화 범위를 직접 확인합니다.',
  },
  {
    icon: '↺',
    tone: 'green',
    title: '직접 삭제',
    desc: '분석에 사용된 데이터는 언제든 직접 삭제할 수 있습니다.',
  },
  {
    icon: '◐',
    tone: 'red',
    title: '공유 기본 비공개',
    desc: '프로필 공개 여부는 기본적으로 나만 보기로 설정됩니다.',
  },
]
</script>

<template>
  <footer class="footer">
    <div class="footer-container">
      <p class="footer-title">데이터 보호 원칙</p>
      <div class="principles">
        <div v-for="p in principles" :key="p.title" class="principle">
          <div class="principle-icon" :class="p.tone">{{ p.icon }}</div>
          <p class="principle-name">{{ p.title }}</p>
          <p class="principle-desc">{{ p.desc }}</p>
        </div>
      </div>
    </div>
  </footer>
</template>

<style scoped>
.footer {
  position: relative;
  padding: 37px 260px 44px;
  background: var(--dm-surface-white-55);
  border-top: 1px solid var(--dm-violet-18-8);
  backdrop-filter: blur(5px);
  font-family: var(--dm-font-en);
}
.footer-container {
  display: flex;
  flex-direction: column;
  gap: 22px;
  max-width: var(--dm-container-max);
  width: 100%;
}
.footer-title {
  font-size: 12.1px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-62);
}

.principles {
  display: flex;
  justify-content: center;
  gap: 48px;
}
.principle {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
}
.principle-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: var(--dm-radius-md);
  font-size: 16px;
}
.principle-icon.blue {
  background: var(--dm-blue-81-25);
  color: var(--dm-blue-63);
}
.principle-icon.green {
  background: var(--dm-spring-green-77-35);
  color: var(--dm-spring-green-40);
}
.principle-icon.red {
  background: var(--dm-red-82-30);
  color: var(--dm-red-62);
}
.principle-name {
  padding-top: 6px;
  font-size: 13.9px;
  line-height: var(--dm-lh-tight);
  color: var(--dm-violet-18);
}
.principle-desc {
  font-size: 13.1px;
  line-height: var(--dm-line-height-relaxed);
  color: var(--dm-grey-43);
}

/* 좁은 화면 대응 (Figma 는 1920px 고정 폭 기준) */
@media (max-width: 1200px) {
  .footer {
    padding: 37px 32px 44px;
  }
  .principles {
    flex-direction: column;
    gap: 24px;
  }
}
</style>
