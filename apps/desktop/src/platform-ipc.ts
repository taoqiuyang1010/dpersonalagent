/** Shared names for the desktop Platform bridge. */
/** Private desktop channels; the Platform renderer receives bootstrap and locale updates. */
export const PLATFORM_IPC = {
  bootstrap: 'deepersonal-platform:bootstrap',
  localeChanged: 'deepersonal-platform:locale-changed',
  open: 'deepersonal-platform:open',
  bounds: 'deepersonal-platform:bounds',
  close: 'deepersonal-platform:close',
} as const

/** Resolved Platform language; Desktop resolves the system preference before sending it. */
export type PlatformLocale = 'en_US' | 'zh_CN'
