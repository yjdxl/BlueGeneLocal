import { reactive } from 'vue'
import type { ExamOrder, QuizMode, QuizRouteParams, QuizSource } from './types'

export type TabName = 'banks' | 'wrong' | 'favs' | 'mine'

export type Route =
  | { name: 'banks' }
  | { name: 'wrong' }
  | { name: 'favs' }
  | { name: 'mine' }
  | { name: 'bank'; bankKey: string }
  | { name: 'quiz'; params: QuizRouteParams }

export const TAB_ORDER: readonly TabName[] = ['banks', 'wrong', 'favs', 'mine']

export interface RouterState {
  current: Route
  direction: 'push' | 'pop' | 'none'
  revision: number
  lastTab: TabName
}

export const router = reactive<RouterState>({
  current: { name: 'banks' },
  direction: 'none',
  revision: 0,
  lastTab: 'banks',
})

const TAB_NAMES: readonly string[] = ['banks', 'wrong', 'favs', 'mine']

function isTabName(name: string): name is TabName {
  return TAB_NAMES.includes(name)
}

function isQuizMode(value: string | null): value is QuizMode {
  return value === 'practice' || value === 'exam' || value === 'recite'
}

function isQuizSource(value: string | null): value is QuizSource {
  return value === 'all' || value === 'wrong' || value === 'fav'
}

function isOrder(value: string | null): value is ExamOrder {
  return value === 'random' || value === 'seq'
}

export function parseHash(hash: string): Route {
  const raw = hash.replace(/^#\/?/, '')
  const [pathPart, queryPart = ''] = raw.split('?')
  const path = pathPart.replace(/\/+$/, '') || 'banks'
  const params = new URLSearchParams(queryPart)

  if (path === 'bank') {
    const key = params.get('key') ?? ''
    if (key) return { name: 'bank', bankKey: key }
    return { name: 'banks' }
  }
  if (path === 'quiz') {
    const key = params.get('key') ?? ''
    const mode = params.get('mode')
    const source = params.get('source')
    const countRaw = Number.parseInt(params.get('count') ?? '-1', 10)
    const limitRaw = Number.parseInt(params.get('limit') ?? '0', 10)
    const orderRaw = params.get('order')
    if (key && isQuizMode(mode) && isQuizSource(source)) {
      return {
        name: 'quiz',
        params: {
          bankKey: key,
          mode,
          source,
          count: Number.isFinite(countRaw) ? countRaw : -1,
          order: isOrder(orderRaw) ? orderRaw : 'seq',
          limit: Number.isFinite(limitRaw) && limitRaw > 0 ? limitRaw : 0,
        },
      }
    }
    return { name: 'banks' }
  }
  if (isTabName(path)) return { name: path }
  return { name: 'banks' }
}

export function buildHash(route: Route): string {
  switch (route.name) {
    case 'banks':
    case 'wrong':
    case 'favs':
    case 'mine':
      return `#/${route.name}`
    case 'bank':
      return `#/bank?key=${encodeURIComponent(route.bankKey)}`
    case 'quiz': {
      const p = route.params
      const query = new URLSearchParams({
        key: p.bankKey,
        mode: p.mode,
        source: p.source,
        count: String(p.count),
        order: p.order,
        limit: String(p.limit),
      })
      return `#/quiz?${query.toString()}`
    }
  }
}

export function routeDepth(route: Route): number {
  if (route.name === 'bank') return 1
  if (route.name === 'quiz') return 2
  return 0
}

export function isTabRoute(route: Route): route is { name: TabName } {
  return isTabName(route.name)
}

function applyRoute(route: Route, direction: 'push' | 'pop' | 'none'): void {
  router.current = route
  router.direction = direction
  router.revision += 1
  if (isTabRoute(route)) router.lastTab = route.name
}

function pushHistory(route: Route, replace: boolean): void {
  const url = `${window.location.pathname}${window.location.search}${buildHash(route)}`
  const currentState = window.history.state as Record<string, unknown> | null
  const isRoot = Boolean(currentState?.bglRoot)
  const state = replace
    ? { ...(currentState ?? {}), bgl: true, bglRoot: isRoot }
    : { bgl: true, bglRoot: false }
  if (replace) window.history.replaceState(state, '', url)
  else window.history.pushState(state, '', url)
}

export function navigate(route: Route, replace = false): void {
  const previous = router.current
  if (buildHash(previous) === buildHash(route)) return
  const nextDepth = routeDepth(route)
  const prevDepth = routeDepth(previous)
  const direction: 'push' | 'pop' | 'none' =
    nextDepth > prevDepth ? 'push' : nextDepth < prevDepth ? 'pop' : 'none'
  pushHistory(route, replace)
  applyRoute(route, direction)
}

export function goBack(fallback: Route = { name: 'banks' }): void {
  const currentState = window.history.state as Record<string, unknown> | null
  if (currentState?.bgl && !currentState.bglRoot) {
    window.history.back()
  } else {
    navigate(fallback, true)
  }
}

/** 切换四 Tab：从题库进入其它 Tab 时写入一条历史记录，使系统返回先回到题库。 */
export function switchTab(target: TabName): void {
  const current = router.current
  if (!isTabRoute(current)) {
    navigate({ name: target })
    return
  }
  if (current.name === target) return
  const currentState = (window.history.state as Record<string, unknown> | null) ?? {}

  if (target === 'banks') {
    if (currentState.bglTab) {
      window.history.back()
    } else {
      pushHistory({ name: 'banks' }, true)
      applyRoute({ name: 'banks' }, 'none')
    }
    return
  }

  if (current.name === 'banks') {
    const url = `${window.location.pathname}${window.location.search}${buildHash({ name: target })}`
    window.history.pushState({ bgl: true, bglRoot: false, bglTab: true }, '', url)
    applyRoute({ name: target }, 'none')
    return
  }

  // 已在非首页 Tab 之间切换：替换当前 Tab 记录，不增加返回栈。
  pushHistory({ name: target }, true)
  const state = window.history.state as Record<string, unknown> | null
  if (state) window.history.replaceState({ ...state, bglTab: Boolean(currentState.bglTab) }, '', window.location.href)
  applyRoute({ name: target }, 'none')
}

function syncFromLocation(): void {
  const next = parseHash(window.location.hash)
  const previous = router.current
  if (buildHash(previous) === buildHash(next)) return
  const nextDepth = routeDepth(next)
  const prevDepth = routeDepth(previous)
  const direction: 'push' | 'pop' | 'none' =
    nextDepth < prevDepth ? 'pop' : nextDepth > prevDepth ? 'push' : 'none'
  applyRoute(next, direction)
}

let routerStarted = false

export function setupRouter(): void {
  if (routerStarted) return
  routerStarted = true

  const initial = parseHash(window.location.hash)
  const currentState = window.history.state as Record<string, unknown> | null
  if (!currentState?.bgl) {
    const url = `${window.location.pathname}${window.location.search}${buildHash(initial)}`
    window.history.replaceState({ bgl: true, bglRoot: true }, '', url)
  }
  applyRoute(initial, 'none')

  window.addEventListener('popstate', syncFromLocation)
  window.addEventListener('hashchange', syncFromLocation)
}

export function openBank(bankKey: string): void {
  navigate({ name: 'bank', bankKey })
}

export function openQuiz(params: QuizRouteParams): void {
  navigate({ name: 'quiz', params })
}

export function quizHash(params: QuizRouteParams): string {
  return buildHash({ name: 'quiz', params })
}