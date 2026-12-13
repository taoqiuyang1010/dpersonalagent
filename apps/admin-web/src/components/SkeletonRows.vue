<script setup lang="ts">
/** Table body placeholder rendered while a list request is pending. */
withDefaults(defineProps<{ rows?: number; cols?: number }>(), { rows: 6, cols: 5 })
</script>

<template>
  <tr v-for="row in rows" :key="row" aria-hidden="true">
    <td v-for="col in cols" :key="col">
      <span class="skeleton-line" :class="{ wide: col === 1, short: col > 2 }" />
    </td>
  </tr>
</template>
