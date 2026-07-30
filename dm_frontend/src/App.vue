<!--
  App.vue = 최상위 껍데기
  라우트의 meta.layout 값에 따라 레이아웃을 골라 씌운다.
    meta: { layout: 'landing' } → LandingLayout
    meta: { layout: 'app' }     → AppLayout (로그인 후 서비스 화면)
    (지정 없음)                  → DefaultLayout (로그인·회원가입)
-->
<script setup>
import { computed } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import DefaultLayout from '@/layouts/DefaultLayout.vue'
import LandingLayout from '@/layouts/LandingLayout.vue'
import AppLayout from '@/layouts/AppLayout.vue'
import ToastHost from '@/components/common/ToastHost.vue'

const route = useRoute()

const layouts = {
  default: DefaultLayout,
  landing: LandingLayout,
  app: AppLayout,
}

const layout = computed(() => layouts[route.meta.layout] ?? DefaultLayout)
</script>

<template>
  <component :is="layout">
    <RouterView />
  </component>

  <!-- 어느 화면에서든 토스트가 뜰 수 있게 여기 한 번만 붙여 둔다 -->
  <ToastHost />
</template>
