<template>
  <label class="range-row">
    <span class="range-head"><span>{{ label }}</span><b>{{ formattedValue }}{{ suffix }}</b></span>
    <input :value="value" type="range" :min="min" :max="max" :step="step" @input="onInput" />
  </label>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(defineProps<{
  label: string
  value: number
  min: number
  max: number
  step: number
  suffix?: string
}>(), { suffix: '' })

const emit = defineEmits<{ (event: 'update', value: number): void }>()
const formattedValue = computed(() => Number.isInteger(props.step) ? String(props.value) : props.value.toFixed(1))

function onInput(event: Event) {
  emit('update', Number((event.target as HTMLInputElement).value))
}
</script>
