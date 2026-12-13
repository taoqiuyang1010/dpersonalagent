<script setup lang="ts">
import { computed } from 'vue'
import type { RowAction } from './rowActions'

const props = withDefaults(defineProps<{ actions: RowAction[]; inline?: number; busy?: boolean }>(), {
  inline: 2,
  busy: false,
})
const emit = defineEmits<{ select: [key: string] }>()

const visible = computed(() => props.actions.slice(0, props.inline))
const overflow = computed(() => props.actions.slice(props.inline))

function toneClass(tone: RowAction['tone']): string {
  if (tone === 'danger') return 'danger'
  if (tone === 'ok') return 'ok'
  return ''
}
</script>

<template>
  <div class="row-actions" @click.stop>
    <button
      v-for="action in visible"
      :key="action.key"
      class="btn sm"
      :class="toneClass(action.tone)"
      type="button"
      :disabled="action.disabled || busy"
      @click="emit('select', action.key)"
    >
      {{ action.label }}
    </button>
    <v-menu v-if="overflow.length" location="bottom end">
      <template #activator="{ props: activatorProps }">
        <button v-bind="activatorProps" class="btn sm" type="button" :disabled="busy" aria-label="更多操作">更多</button>
      </template>
      <v-list density="compact">
        <v-list-item
          v-for="action in overflow"
          :key="action.key"
          :title="action.label"
          :disabled="action.disabled"
          @click="emit('select', action.key)"
        />
      </v-list>
    </v-menu>
  </div>
</template>
