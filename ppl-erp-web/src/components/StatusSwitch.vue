<script setup lang="ts">
import { computed } from 'vue'
import { ElSwitch } from 'element-plus'

const props = withDefaults(defineProps<{
  modelValue: boolean
  disabled?: boolean
  activeLabel?: string
  inactiveLabel?: string
}>(), {
  disabled: false,
  activeLabel: '已启用',
  inactiveLabel: '已停用',
})

const emit = defineEmits<{
  change: []
}>()

const statusText = computed(() => (props.modelValue ? props.activeLabel : props.inactiveLabel))
const tooltip = computed(() => {
  if (props.disabled) return statusText.value
  return props.modelValue ? `${props.activeLabel}，点击停用` : `${props.inactiveLabel}，点击启用`
})

function handleChange() {
  if (props.disabled) return
  emit('change')
}
</script>

<template>
  <span class="status-switch-wrap" :title="tooltip" @click.stop @dblclick.stop>
    <ElSwitch
      class="status-switch"
      :model-value="modelValue"
      :disabled="disabled"
      :aria-label="statusText"
      @change="handleChange"
    />
  </span>
</template>

<style scoped>
.status-switch-wrap {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  vertical-align: middle;
}

.status-switch {
  --el-switch-on-color: #1f53a6;
  --el-switch-off-color: #cfd6e2;
  --el-switch-core-width: 40px;
  height: 22px;
}

.status-switch :deep(.el-switch__core) {
  min-width: 40px;
  height: 22px;
  border-radius: 11px;
}

.status-switch :deep(.el-switch__core .el-switch__action) {
  width: 18px;
  height: 18px;
}

.status-switch.is-checked :deep(.el-switch__core .el-switch__action) {
  left: calc(100% - 19px);
}

.status-switch.is-disabled {
  opacity: 0.72;
}
</style>
