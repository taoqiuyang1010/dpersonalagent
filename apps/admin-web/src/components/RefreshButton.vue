<script setup lang="ts">
/**
 * Refresh control shared by every list page. The ↻ glyph spins while a load is
 * running, so the button itself shows the refresh even when the table keeps its
 * current rows on screen.
 */
const props = withDefaults(defineProps<{ loading?: boolean }>(), { loading: false })
const emit = defineEmits<{ refresh: [] }>()
</script>

<template>
  <button class="btn" type="button" :disabled="props.loading" :aria-busy="props.loading" @click="emit('refresh')">
    <span class="glyph" :class="{ spinning: props.loading }" aria-hidden="true">↻</span> 刷新
  </button>
</template>

<style scoped>
.glyph { display: inline-block; }
.spinning { animation: refresh-spin 900ms linear infinite; }
@keyframes refresh-spin { to { transform: rotate(360deg); } }
@media (prefers-reduced-motion: reduce) { .spinning { animation: none; } }
</style>
