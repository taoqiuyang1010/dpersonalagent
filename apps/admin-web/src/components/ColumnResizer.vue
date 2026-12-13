<script setup lang="ts">
/**
 * Drag handle on a table header's trailing edge. The owning table keeps the
 * widths; this control only reports gestures, so both plain tables and
 * Vuetify headers can host it.
 */
const props = defineProps<{ column: string; label: string }>()
const emit = defineEmits<{ start: [column: string, event: PointerEvent]; nudge: [column: string, delta: number] }>()
</script>

<template>
  <span
    class="column-resizer"
    role="separator"
    aria-orientation="vertical"
    :aria-label="`拖动或用方向键调整「${props.label}」列宽`"
    tabindex="0"
    @pointerdown.prevent="emit('start', props.column, $event)"
    @keydown.left.prevent="emit('nudge', props.column, -16)"
    @keydown.right.prevent="emit('nudge', props.column, 16)"
  />
</template>

<style scoped>
.column-resizer { position: absolute; top: 0; right: -4px; width: 9px; height: 100%; cursor: col-resize; z-index: 1; }
.column-resizer::after { content: ""; position: absolute; top: 30%; bottom: 30%; left: 4px; width: 1px; background: var(--adm-border); }
.column-resizer:hover::after { background: var(--adm-primary); }
.column-resizer:focus-visible { outline: 2px solid var(--adm-primary); outline-offset: -2px; }
.column-resizer:focus-visible::after { background: var(--adm-primary); }
</style>
