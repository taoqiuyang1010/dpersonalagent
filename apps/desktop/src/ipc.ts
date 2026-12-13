import type { DesktopFileActions } from '@deepersonal/client-ui-file-actions/types'
/** Typed preload operations exposed only by the Electron shell. */

export type { DesktopChannelState, DesktopChannelChangeResult } from '@deepersonal/client-ui-settings-general/types'
import type { DesktopChannelBridge, DesktopChannelState } from '@deepersonal/client-ui-settings-general/types'
import type { DesktopKeyboardApi, DesktopShortcutsApi } from '@deepersonal/client-shortcuts/protocol'
import type { IpcMainInvokeEvent } from 'electron'
import type { DesktopBrowserBridge } from '@deepersonal/client-ui-sidebar-browser/types'
import type { DesktopFileDrag } from '@deepersonal/util-file-drag'

/** IPC channel names kept private to the desktop application bundle. */
export const DESKTOP_IPC = {
  fileSave: 'deepersonal-desktop:file-save',
  clipboardImageRead: 'deepersonal-desktop:clipboard-image-read',
  shortcutsInput: 'deepersonal-desktop:shortcuts-input',
  shortcutsCloseWindow: 'deepersonal-desktop:shortcuts-close-window',
  shortcutsGet: 'deepersonal-desktop:shortcuts-get',
  shortcutsEdit: 'deepersonal-desktop:shortcuts-edit',
  shortcutsChanged: 'deepersonal-desktop:shortcuts-changed',
  shortcutsRecording: 'deepersonal-desktop:shortcuts-recording',
  boot: 'deepersonal-desktop:boot',
  serverAccountProfile: 'deepersonal-desktop:server-account-profile',
  serverAccountLogout: 'deepersonal-desktop:server-account-logout',
  knowledgeBases: 'deepersonal-desktop:knowledge-bases',
  knowledgeCreateBase: 'deepersonal-desktop:knowledge-create-base',
  knowledgeUpdateBase: 'deepersonal-desktop:knowledge-update-base',
  knowledgeDeleteBase: 'deepersonal-desktop:knowledge-delete-base',
  knowledgeDocuments: 'deepersonal-desktop:knowledge-documents',
  knowledgeUpload: 'deepersonal-desktop:knowledge-upload',
  knowledgeDeleteDocument: 'deepersonal-desktop:knowledge-delete-document',
  knowledgeReparse: 'deepersonal-desktop:knowledge-reparse',
  knowledgeDocumentDownload: 'deepersonal-desktop:knowledge-document-download',
  workbench: 'deepersonal-desktop:workbench',
  skillsList: 'deepersonal-desktop:skills-list',
  skillsDetail: 'deepersonal-desktop:skills-detail',
  skillsCreate: 'deepersonal-desktop:skills-create',
  skillsUpdate: 'deepersonal-desktop:skills-update',
  skillsDisable: 'deepersonal-desktop:skills-disable',
  skillsDelete: 'deepersonal-desktop:skills-delete',
  skillsUpload: 'deepersonal-desktop:skills-upload',
  skillsImport: 'deepersonal-desktop:skills-import',
  skillsImportUrl: 'deepersonal-desktop:skills-import-url',
  skillsCandidates: 'deepersonal-desktop:skills-candidates',
  skillsReview: 'deepersonal-desktop:skills-review',
  skillsDeleteResource: 'deepersonal-desktop:skills-delete-resource',
  skillsInspect: 'deepersonal-desktop:skills-inspect',
  skillsSync: 'deepersonal-desktop:skills-sync',
  enterWorkspace: 'deepersonal-desktop:enter-workspace',
  onboardingActive: 'deepersonal-desktop:onboarding-active',
  onboardingApiKey: 'deepersonal-desktop:onboarding-api-key',
  bootFailed: 'deepersonal-desktop:boot-failed',
  browserAcquire: 'deepersonal-desktop:browser-acquire',
  browserRelease: 'deepersonal-desktop:browser-release',
  browserOpenRequested: 'deepersonal-desktop:browser-open-requested',
  directoryPick: 'deepersonal-desktop:directory-pick',
  fileDragPrepare: 'deepersonal-desktop:file-drag-prepare',
  fileDragCancel: 'deepersonal-desktop:file-drag-cancel',
  fileDragStart: 'deepersonal-desktop:file-drag-start',
  fileDragRelease: 'deepersonal-desktop:file-drag-release',
  deviceInfo: 'deepersonal-desktop:device-info',
  localeBootstrap: 'deepersonal-desktop:locale-bootstrap',
  localeChanged: 'deepersonal-desktop:locale-changed',
  updatesChannelGet: 'deepersonal-desktop:updates-channel-get',
  updatesChannelSet: 'deepersonal-desktop:updates-channel-set',
  updatesChannelChanged: 'deepersonal-desktop:updates-channel-changed',
  updatesStatus: 'deepersonal-desktop:updates-status',
  updatesOpen: 'deepersonal-desktop:updates-open',
  updatesPresentation: 'deepersonal-desktop:updates-presentation',
  nativeThemeSet: 'deepersonal-desktop:native-theme-set',
  windowFullscreen: 'deepersonal-desktop:window-fullscreen',
  windowsAppearance: 'deepersonal-desktop:windows-appearance',
  windowsMenu: 'deepersonal-desktop:windows-menu',
} as const

/** Desktop release update state rendered by desktop-owned UI. */
export type DesktopUpdatePreparationFailureKind = 'stop-failed' | 'tasks-changed' | 'tasks-unavailable' | 'fullscreen-timeout'

export interface DesktopUpdateState {
  readonly phase: 'idle' | 'checking' | 'available' | 'downloading' | 'verifying' | 'installing' | 'ready' | 'error'
  readonly version?: string
  readonly message?: string
  /** Main-owned diagnostics without subprocess output or credentials; hidden until expanded. */
  readonly technicalDetails?: string
  readonly percent?: number
  readonly failedOperation?: 'check' | 'download' | 'install' | 'configuration'
  /** Main-owned preparation cause; UI wording is selected by the active locale. */
  readonly preparationFailure?: DesktopUpdatePreparationFailureKind
  /** Current filesystem failure, independent of previous cache cleanup attempts. */
  readonly downloadFailure?: 'space' | 'permission' | 'busy'
}

/** Classified failure copy selected by the Web locale without exposing raw updater diagnostics. */
export type DesktopUpdateFailureKind =
  | 'configuration'
  | 'check'
  | 'check-network'
  | 'download'
  | 'download-network'
  | 'download-space'
  | 'download-permission'
  | 'download-busy'
  | 'install'
  | 'install-network'
  | 'stop-failed'
  | 'tasks-changed'
  | 'tasks-unavailable'
  | 'fullscreen-timeout'

/** Semantic status content; actions open main-process confirmation dialogs only. */
export interface DesktopUpdatePresentation {
  readonly phase: DesktopUpdateState['phase']
  readonly version?: string
  readonly percent?: number
  readonly failure?: DesktopUpdateFailureKind
  readonly configurationError?: DesktopChannelState['error']
}

/** Signed-in server identity for the desktop account launcher. */
export interface DesktopServerAccountProfile {
  readonly id: string
  readonly login: string
  readonly displayName: string
}

/** Product documents cannot supply update versions, package URLs, or installation authorization. */
export interface DeepersonalDesktopProductApi {
  readonly fileActions: DesktopFileActions
  readonly protocolVersion: 1
  readonly browser: DesktopBrowserBridge
  readonly fileDrag: DesktopFileDrag
  readonly keyboard: DesktopKeyboardApi
  readonly shortcuts: DesktopShortcutsApi
  readonly serverAccount: {
    profile(): Promise<DesktopServerAccountProfile | null>
    logout(): Promise<void>
  }
  readonly knowledge: {
    bases(visibility: string, query: string): Promise<unknown>
    createBase(input: { name: string; description: string; visibility: string }): Promise<unknown>
    updateBase(id: string, input: { name: string; description: string; visibility: string }): Promise<unknown>
    deleteBase(id: string): Promise<void>
    documents(baseId: string): Promise<unknown>
    upload(baseId: string, fileName: string, mimeType: string, bytes: string): Promise<unknown>
    deleteDocument(baseId: string, documentId: string): Promise<void>
    reparse(baseId: string, documentId: string): Promise<unknown>
    download(baseId: string, documentId: string, fileName: string, mode: 'open' | 'save'): Promise<{ saved: boolean; path: string | null }>
  }
  readonly workbench: {
    load(from: string, to: string): Promise<unknown>
  }
  readonly skills: {
    list(scope?: string): Promise<unknown>
    detail(id: string): Promise<unknown>
    create(input: unknown): Promise<unknown>
    update(id: string, input: unknown): Promise<unknown>
    disable(id: string): Promise<void>
    remove(id: string): Promise<void>
    upload(id: string, fileName: string, mimeType: string, bytes: string): Promise<unknown>
    importFile(fileName: string, bytes: string, visibility: string): Promise<unknown>
    importUrl(url: string, visibility: string, path?: string): Promise<unknown>
    candidates(url: string): Promise<Array<{ path: string; name: string }>>
    inspect(fileName: string, bytes: string): Promise<unknown>
    deleteResource(id: string, resourceId: string): Promise<void>
    review(id: string, decision: string, comment: string): Promise<unknown>
    sync(): Promise<unknown>
  }
  /**
   * Local machine description for the feedback questionnaire.
   * @returns `name=value` fields separated by `; `, with no hostname, user name, or serial number.
   */
  deviceInfo(): Promise<string>
  readonly updates: {
    readonly channels: DesktopChannelBridge
    status(): Promise<DesktopUpdatePresentation>
    open(): Promise<void>
    subscribe(listener: (state: DesktopUpdatePresentation) => void): () => void
  }
}

/** Scheme of Desktop-owned application documents. */
export const SCHEME = 'deepersonal-app'

/**
 * Reject IPC outside the allowed Desktop document origins.
 * @param event - IPC caller whose frame URL supplies the origin.
 * @param hostnames - Desktop document hosts allowed for this operation.
 */
export function assertDesktopSender(event: IpcMainInvokeEvent, hostnames: readonly string[]): void {
  const senderFrame = event.senderFrame
  if (senderFrame === null) throw new Error('deepersonal desktop: rejected IPC without a sender frame')
  const url = new URL(senderFrame.url)
  if (url.protocol !== `${SCHEME}:` || !hostnames.includes(url.hostname)) {
    throw new Error('deepersonal desktop: rejected IPC from an unowned renderer')
  }
}
