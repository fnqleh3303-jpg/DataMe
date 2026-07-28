<!--
  HomeView = "페이지 한 장" ('/' 주소에 연결됨)
  아래는 부품(BaseButton)과 스토어(공용 창고)를 함께 써보는 예시.
-->
<script setup>
import { useCounterStore } from '@/stores/counter'
import BaseButton from '@/components/common/BaseButton.vue'

const counter = useCounterStore()
</script>

<template>
  <section>
    <h1>Home</h1>
    <p>기초 뼈대가 준비됐어요. 여기부터 화면을 만들면 됩니다.</p>

    <div class="demo">
      <p>공용 창고(store) 값: {{ counter.count }} (2배: {{ counter.doubleCount }})</p>
      <BaseButton @click="counter.increment">+1</BaseButton>
    </div>
  </section>
</template>

<style scoped>
.demo {
  margin-top: 1.5rem;
  display: flex;
  align-items: center;
  gap: 1rem;
}
</style>
