<!--
  App.vue = 최상위 껍데기
  라우트의 meta.layout 값에 따라 레이아웃을 골라 씌운다.
    meta: { layout: 'landing' } → LandingLayout
    (지정 없음)                  → DefaultLayout
-->
<script setup>
import { computed } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import DefaultLayout from '@/layouts/DefaultLayout.vue'
import LandingLayout from '@/layouts/LandingLayout.vue'

const route = useRoute()

const layouts = {
  default: DefaultLayout,
  landing: LandingLayout,
}

const layout = computed(() => layouts[route.meta.layout] ?? DefaultLayout)
</script>

<template>
  <component :is="layout">
    <RouterView />
  </component>
</template>
