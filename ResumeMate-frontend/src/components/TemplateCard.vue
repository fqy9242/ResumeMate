<template>
  <button
    type="button"
    class="template-card"
    :class="{ active: template.active }"
    :aria-pressed="template.active"
    @click="$emit('select', template)"
  >
    <span class="quick-icon"><Icon :name="template.icon" :size="24" /></span>
    <span>
      <strong>{{ template.title }}</strong>
      <small>{{ template.desc }}</small>
    </span>
    <Icon v-if="template.active" name="check" :size="22" />
  </button>
</template>

<script setup>
import Icon from './Icon.vue'

defineProps({
  template: {
    type: Object,
    required: true,
  },
})

defineEmits(['select'])
</script>
