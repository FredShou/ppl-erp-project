import { computed, reactive } from 'vue'

const unsavedByRoute = reactive<Record<string, boolean>>({})

export function setRouteUnsaved(routePath: string, dirty: boolean) {
  if (dirty) {
    unsavedByRoute[routePath] = true
  } else {
    delete unsavedByRoute[routePath]
  }
}

export function isRouteUnsaved(routePath: string): boolean {
  return Boolean(unsavedByRoute[routePath])
}

export function hasAnyRouteUnsaved(routePaths: readonly string[]): boolean {
  return routePaths.some((path) => Boolean(unsavedByRoute[path]))
}

export const hasAnyUnsavedChanges = computed(() =>
  Object.values(unsavedByRoute).some(Boolean),
)

export function clearAllUnsavedChanges() {
  for (const key of Object.keys(unsavedByRoute)) {
    delete unsavedByRoute[key]
  }
}
