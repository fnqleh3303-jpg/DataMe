<!--
  RelationTabs = 종합 / 친구 / 연인 / 가족 / 동료 / 기타 탭 (Figma 231:1196)

  v-model 로 선택된 관계 key 를 주고받는다. '종합'이 기본값이다.

  ⚠️ 시안의 활성 탭 밑줄은 #111, 탭 구분선은 #e8e8e8 인데 둘 다 이 화면의
     보라·크림 팔레트에 없는 값이다(다른 값은 모두 Prism 팔레트).
     디자이너가 갱신하지 않은 잔여값으로 보고, 눈에 같아 보이는
     팔레트 색(--dm-text-heading / --dm-border-violet-40)으로 바꿨다.
-->
<script setup>
const model = defineModel({ type: String, required: true })

defineProps({
  // [{ key, label }] — key 가 v-model 값이 된다
  tabs: {
    type: Array,
    required: true,
  },
})
</script>

<template>
  <div class="tabs" role="tablist">
    <button
      v-for="tab in tabs"
      :key="tab.key"
      type="button"
      role="tab"
      class="tab"
      :class="{ active: model === tab.key }"
      :aria-selected="model === tab.key"
      @click="model = tab.key"
    >
      {{ tab.label }}
    </button>
  </div>
</template>

<style scoped>
.tabs {
  display: flex;
  align-items: flex-start;
  gap: 4px;
  height: 46px;
  border-bottom: 1px solid var(--dm-border-violet-40);
}

.tab {
  padding: 12px 16px;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  font-size: 13px;
  font-weight: 500;
  line-height: var(--dm-lh-tight);
  color: var(--dm-text-muted);
  white-space: nowrap;
  cursor: pointer;
  transition:
    color 0.2s,
    background 0.2s;
}
.tab:hover:not(.active) {
  color: var(--dm-brand-purple);
}

.tab.active {
  border-bottom-color: var(--dm-text-heading);
  background: var(--dm-gradient-brand);
  color: #fff;
}
</style>
