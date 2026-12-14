<script setup lang="ts">
import { computed } from 'vue'
import { ElFormItem, ElInput, ElSwitch } from 'element-plus'
import type { PartnerRoleFields } from '../../api/businessPartners'

const role = defineModel<PartnerRoleFields>({ required: true })

const commercialFields = [
  { key: 'paymentTerm', label: '付款期限', limit: 120 },
  { key: 'priceTerm', label: '价格条款', limit: 120 },
] as const

const bankFields = [
  { key: 'accountNumber', label: '账号', limit: 80 },
  { key: 'bankName', label: '开户行', limit: 120 },
  { key: 'internationalCode', label: '国际代码', limit: 40 },
  { key: 'taxNumber', label: '税号', limit: 80 },
] as const

const fields = computed(() => role.value.kind === 'BANK' ? bankFields : commercialFields)
</script>

<template>
  <template v-if="role.kind">
    <ElFormItem v-for="{ key, label, limit } in fields" :key="key" :label="label">
      <ElInput v-model.trim="role[key]" :maxlength="limit" />
    </ElFormItem>
    <ElFormItem v-if="role.kind === 'EXPORTER_IMPORTER'" label="有图片">
      <ElSwitch v-model="role.hasImage" aria-label="有图片" inline-prompt active-text="是" inactive-text="否" />
    </ElFormItem>
    <ElFormItem label="停用">
      <ElSwitch v-model="role.disabled" aria-label="停用身份" inline-prompt active-text="是" inactive-text="否" />
    </ElFormItem>
  </template>
</template>
