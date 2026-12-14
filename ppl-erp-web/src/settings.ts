import type { Component } from 'vue'
import { partnerKinds } from './api/businessPartners'
import { canRead } from './auth'

interface SettingPage {
  key: string
  title: string
  component?: () => Promise<{ default: Component }>
  permission?: string | string[]
}

const groups: { title: string; pages: SettingPage[]; defaultOpen?: boolean }[] = [
  {
    title: '概要',
    defaultOpen: true,
    pages: [
      { key: 'country-regions', title: '国家(地区)', component: () => import('./views/base-config/CountryRegions.vue') },
      { key: 'currencies', title: '货币', component: () => import('./views/base-config/Currencies.vue') },
      { key: 'measurement-units', title: '量度单位', component: () => import('./views/base-config/MeasurementUnits.vue') },
      { key: 'payment-methods', title: '付款方式', component: () => import('./views/base-config/PaymentMethods.vue') },
      { key: 'price-terms', title: '价格条款', component: () => import('./views/base-config/PriceTerms.vue') },
      { key: 'shipping-methods', title: '船运方法', component: () => import('./views/base-config/ShippingMethods.vue') },
      { key: 'expense-types', title: '费用类型', component: () => import('./views/base-config/ExpenseTypes.vue') },
    ],
  },
  {
    title: '公司',
    pages: [
      { key: 'warehouses', title: '仓库', component: () => import('./views/base-config/Warehouses.vue') },
    ],
  },
  {
    title: '成衣',
    pages: [
      { key: 'seasons', title: '季节', component: () => import('./views/base-config/Seasons.vue') },
      { key: 'garment-types', title: '成衣类型', component: () => import('./views/base-config/GarmentTypes.vue') },
      { key: 'style-numbers', title: '款号' },
      { key: 'material-types', title: '物料种类' },
      { key: 'materials', title: '物料' },
      { key: 'color-families', title: '色系' },
      { key: 'color-cards', title: '色卡' },
      { key: 'sizes', title: '尺码' },
      { key: 'measurement-methods', title: '量度方法' },
      { key: 'material-usages', title: '物料用途' },
      { key: 'processing-categories', title: '加工类别', component: () => import('./views/base-config/ProcessingCategories.vue') },
      { key: 'seam-lengths', title: '缉缝长度', component: () => import('./views/base-config/SeamLengthConfig.vue') },
      { key: 'process-vocabularies', title: '工序词库', component: () => import('./views/base-config/ProcessVocabularies.vue') },
      { key: 'style-process-sheets', title: '款式工序表', component: () => import('./views/base-config/StyleProcessSheets.vue') },
      { key: 'action-codes', title: '动作代码', component: () => import('./views/base-config/ActionCodes.vue') },
      { key: 'standard-times', title: '工序大类', component: () => import('./views/base-config/StandardTimes.vue') },
      { key: 'inspection-categories', title: '检验类别' },
      { key: 'inspection-items', title: '检验项目' },
    ],
  },
  {
    title: '相关公司',
    defaultOpen: true,
    pages: [
      {
        key: 'business-partners', title: '往来单位',
        component: () => import('./views/base-config/BusinessPartners.vue'),
        permission: partnerKinds.map(({ module }) => module),
      },
    ],
  },
  {
    title: '其他',
    pages: [
      { key: 'custom-lookups', title: '自定义查找' },
      { key: 'remark-types', title: '备注类型' },
      { key: 'remark-codes', title: '备注代码维护' },
      { key: 'image-storage', title: '图片存储' },
      { key: 'file-exchange', title: '文件交换' },
      { key: 'code-mappings', title: '代码对照' },
    ],
  },
]

const blankPage = () => import('./views/base-config/BlankSetting.vue')

export const settingsGroups = groups.map(({ title, pages, defaultOpen = false }) => ({
  title,
  defaultOpen,
  routes: pages.map((page) => ({
    path: `/base-config/${page.key}`,
    meta: {
      title: page.title,
      category: title,
      settings: true,
      permission: page.permission ?? (page.component ? page.key : undefined),
    },
    component: page.component ?? blankPage,
  })),
}))

export const partnerLegacyRoutes = partnerKinds.map(({ module, key }) => ({
  path: `/base-config/${module}`,
  redirect: { path: '/base-config/business-partners', query: { kind: key } },
}))

export function canReadSetting(permission: unknown) {
  if (Array.isArray(permission)) return permission.some((module) => typeof module === 'string' && canRead(module))
  return typeof permission !== 'string' || canRead(permission)
}
