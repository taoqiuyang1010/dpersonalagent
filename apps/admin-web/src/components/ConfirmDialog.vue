<script setup lang="ts">
import { confirmState, settleConfirm } from '../composables/useConfirm'

function onToggle(value: boolean): void {
  if (!value) settleConfirm(false)
}
</script>

<template>
  <v-dialog :model-value="confirmState.open" max-width="420" @update:model-value="onToggle">
    <v-card class="pa-2">
      <v-card-title>{{ confirmState.title }}</v-card-title>
      <v-card-text>{{ confirmState.message }}</v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn variant="text" @click="settleConfirm(false)">取消</v-btn>
        <v-btn :color="confirmState.tone === 'danger' ? 'error' : 'primary'" @click="settleConfirm(true)">{{ confirmState.confirmLabel }}</v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>
