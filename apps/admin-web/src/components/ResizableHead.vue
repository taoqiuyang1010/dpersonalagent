<script setup lang="ts">
import ColumnResizer from './ColumnResizer.vue'
import type { HeadColumn } from './tableColumns'
import { useColumnWidths } from '../composables/useColumnWidths'

/**
 * Header row for a list table. Every column but the last carries a drag handle,
 * and the chosen widths persist per `storageKey`, so a new table gets resizable
 * columns by declaring its columns here instead of writing its own `<thead>`.
 */
const props = defineProps<{ storageKey: string; columns: HeadColumn[] }>()
const { widthOf, startResize, nudge } = useColumnWidths(props.storageKey, props.columns)
</script>

<template>
  <thead>
    <tr>
      <th
        v-for="(column, index) in columns"
        :key="column.key"
        :class="column.class"
        :style="widthOf(column.key)"
      >
        {{ column.label }}
        <ColumnResizer
          v-if="index < columns.length - 1"
          :column="column.key"
          :label="column.label"
          @start="startResize"
          @nudge="nudge"
        />
      </th>
    </tr>
  </thead>
</template>
