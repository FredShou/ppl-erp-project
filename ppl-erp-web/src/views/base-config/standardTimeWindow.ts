export const ACTION_ROW_HEIGHT = 36
const BUFFER_ROWS = 6

export interface ActionWindow { start: number; end: number; above: number; below: number }

export function actionWindow(total: number, scrollTop: number, viewportHeight: number): ActionWindow {
  const visible = Math.ceil(viewportHeight / ACTION_ROW_HEIGHT)
  const first = Math.floor(Math.max(0, scrollTop) / ACTION_ROW_HEIGHT)
  const start = Math.max(0, Math.min(total, first - BUFFER_ROWS))
  const end = Math.min(total, first + visible + BUFFER_ROWS)
  return { start, end, above: start * ACTION_ROW_HEIGHT, below: (total - end) * ACTION_ROW_HEIGHT }
}
