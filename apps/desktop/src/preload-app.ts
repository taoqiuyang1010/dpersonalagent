import type { FileSaveResult } from '@deepersonal/client-ui-file-actions/types'
/** Origin-scoped boot, native directory selection, host paths of picked files, and update presentation with native confirmation actions. */

import type { DesktopChannelState, DesktopChannelChangeResult } from '@deepersonal/client-ui-settings-general/types'
import type { DesktopShortcutInput, ShortcutConfigSnapshot, ShortcutSaveResult } from '@deepersonal/client-shortcuts/protocol'
import { contextBridge, ipcRenderer, webUtils } from 'electron'
import { DESKTOP_IPC, SCHEME, type DeepersonalDesktopProductApi, type DesktopUpdatePresentation } from './ipc.ts'
import { PLATFORM_IPC } from './platform-ipc.ts'
import { markDocumentPlatform, syncWindowFullscreen } from './preload-platform.ts'
import { syncNativeTheme } from './preload-theme.ts'
import { syncWindowsAppearance } from './preload-windows.ts'
import { installMandatoryUpdateOverlay } from './preload-mandatory-overlay.ts'
import { createDesktopBrowserBridge } from './preload-browser.ts'
import type { FileDragHandle } from '@deepersonal/util-file-drag'

function createProductApi(): DeepersonalDesktopProductApi {
  return {
    protocolVersion: 1,
    fileActions: {
      save: request => ipcRenderer.invoke(DESKTOP_IPC.fileSave, request) as Promise<FileSaveResult>,
      readClipboardImage: url => ipcRenderer.invoke(DESKTOP_IPC.clipboardImageRead, url) as
        Promise<{ bytes: Uint8Array; mediaType: string }>,
    },
    browser: createDesktopBrowserBridge(),
    serverAccount: {
      profile: () => ipcRenderer.invoke(DESKTOP_IPC.serverAccountProfile) as Promise<import('./ipc.ts').DesktopServerAccountProfile | null>,
      logout: () => ipcRenderer.invoke(DESKTOP_IPC.serverAccountLogout) as Promise<void>,
    },
    knowledge: {
      bases: (visibility, query) => ipcRenderer.invoke(DESKTOP_IPC.knowledgeBases, visibility, query) as Promise<unknown>,
      createBase: input => ipcRenderer.invoke(DESKTOP_IPC.knowledgeCreateBase, input) as Promise<unknown>,
      updateBase: (id, input) => ipcRenderer.invoke(DESKTOP_IPC.knowledgeUpdateBase, id, input) as Promise<unknown>,
      deleteBase: id => ipcRenderer.invoke(DESKTOP_IPC.knowledgeDeleteBase, id) as Promise<void>,
      documents: baseId => ipcRenderer.invoke(DESKTOP_IPC.knowledgeDocuments, baseId) as Promise<unknown>,
      upload: (baseId, fileName, mimeType, bytes) => ipcRenderer.invoke(DESKTOP_IPC.knowledgeUpload, baseId, fileName, mimeType, bytes) as Promise<unknown>,
      deleteDocument: (baseId, documentId) => ipcRenderer.invoke(DESKTOP_IPC.knowledgeDeleteDocument, baseId, documentId) as Promise<void>,
      reparse: (baseId, documentId) => ipcRenderer.invoke(DESKTOP_IPC.knowledgeReparse, baseId, documentId) as Promise<unknown>,
      download: (baseId, documentId, fileName, mode) => ipcRenderer.invoke(DESKTOP_IPC.knowledgeDocumentDownload, baseId, documentId, fileName, mode) as Promise<{ saved: boolean; path: string | null }>,
    },
    workbench: {
      load: (from, to) => ipcRenderer.invoke(DESKTOP_IPC.workbench, from, to) as Promise<unknown>,
    },
    skills: {
      list: scope => ipcRenderer.invoke(DESKTOP_IPC.skillsList, scope) as Promise<unknown>,
      detail: id => ipcRenderer.invoke(DESKTOP_IPC.skillsDetail, id) as Promise<unknown>,
      create: input => ipcRenderer.invoke(DESKTOP_IPC.skillsCreate, input) as Promise<unknown>,
      update: (id, input) => ipcRenderer.invoke(DESKTOP_IPC.skillsUpdate, id, input) as Promise<unknown>,
      disable: id => ipcRenderer.invoke(DESKTOP_IPC.skillsDisable, id) as Promise<void>,
    remove: id => ipcRenderer.invoke(DESKTOP_IPC.skillsDelete, id) as Promise<void>,
      upload: (id, fileName, mimeType, bytes) => ipcRenderer.invoke(DESKTOP_IPC.skillsUpload, id, fileName, mimeType, bytes) as Promise<unknown>,
      importFile: (fileName, bytes, visibility) => ipcRenderer.invoke(DESKTOP_IPC.skillsImport, fileName, bytes, visibility) as Promise<unknown>,
    importUrl: (url, visibility, path) => ipcRenderer.invoke(DESKTOP_IPC.skillsImportUrl, url, visibility, path) as Promise<unknown>,
    candidates: url => ipcRenderer.invoke(DESKTOP_IPC.skillsCandidates, url) as Promise<Array<{ path: string; name: string }>>,
    inspect: (fileName, bytes) => ipcRenderer.invoke(DESKTOP_IPC.skillsInspect, fileName, bytes) as Promise<unknown>,
      deleteResource: (id, resourceId) => ipcRenderer.invoke(DESKTOP_IPC.skillsDeleteResource, id, resourceId) as Promise<void>,
      review: (id, decision, comment) => ipcRenderer.invoke(DESKTOP_IPC.skillsReview, id, decision, comment) as Promise<unknown>,
      sync: () => ipcRenderer.invoke(DESKTOP_IPC.skillsSync) as Promise<unknown>,
    },
    fileDrag: {
      prepare: (source, requestId) => ipcRenderer.invoke(DESKTOP_IPC.fileDragPrepare, source, requestId) as
        Promise<FileDragHandle | undefined>,
      cancel: (requestId) => { void ipcRenderer.invoke(DESKTOP_IPC.fileDragCancel, requestId).catch((_error: unknown) => {
        // Main-process shutdown cancels any remaining preparations.
      }) },
      start: handle => ipcRenderer.invoke(DESKTOP_IPC.fileDragStart, handle) as Promise<boolean>,
      release: (handle) => { void ipcRenderer.invoke(DESKTOP_IPC.fileDragRelease, handle).catch((_error: unknown) => {
        // Main-process shutdown also releases every prepared file.
      }) },
    },
    deviceInfo: () => ipcRenderer.invoke(DESKTOP_IPC.deviceInfo) as Promise<string>,
    keyboard: {
      closeWindow: revision => ipcRenderer.invoke(DESKTOP_IPC.shortcutsCloseWindow, revision) as Promise<void>,
      subscribe: (listener) => {
        const handle = (_event: Electron.IpcRendererEvent, input: DesktopShortcutInput): void => {
          if (input.kind === 'iframe') {
            const element = document.activeElement
            if (!(element instanceof HTMLIFrameElement) || !element.isConnected
              || !element.matches('iframe[data-sidebar-browser-frame], iframe[data-html-preview]')) return
            if (input.frameName === '' || element.name !== input.frameName) return
          }
          if (input.kind === 'webview') {
            const element = document.activeElement
            if (element?.matches('webview[data-sidebar-browser-frame]') !== true || !element.isConnected
              || input.frameName === '' || element.getAttribute('name') !== input.frameName) return
          }
          listener(input)
        }
        ipcRenderer.on(DESKTOP_IPC.shortcutsInput, handle)
        return () => { ipcRenderer.off(DESKTOP_IPC.shortcutsInput, handle) }
      },
    },
    shortcuts: {
      get: definitions => ipcRenderer.invoke(DESKTOP_IPC.shortcutsGet, definitions) as Promise<ShortcutConfigSnapshot>,
      edit: (edit, revision) => ipcRenderer.invoke(DESKTOP_IPC.shortcutsEdit, edit, revision) as Promise<ShortcutSaveResult>,
      recording: active => ipcRenderer.invoke(DESKTOP_IPC.shortcutsRecording, active) as Promise<void>,
      subscribe(listener) {
        const handle = (_event: Electron.IpcRendererEvent, snapshot: ShortcutConfigSnapshot): void => { listener(snapshot) }
        ipcRenderer.on(DESKTOP_IPC.shortcutsChanged, handle)
        return () => { ipcRenderer.off(DESKTOP_IPC.shortcutsChanged, handle) }
      },
    },
    updates: {
      channels: {
        get: () => ipcRenderer.invoke(DESKTOP_IPC.updatesChannelGet) as Promise<DesktopChannelState>,
        set: channel => ipcRenderer.invoke(DESKTOP_IPC.updatesChannelSet, channel) as Promise<DesktopChannelChangeResult>,
        subscribe(listener) {
          const handle = (_event: Electron.IpcRendererEvent, state: DesktopChannelState): void => { listener(state) }
          ipcRenderer.on(DESKTOP_IPC.updatesChannelChanged, handle)
          return () => { ipcRenderer.off(DESKTOP_IPC.updatesChannelChanged, handle) }
        },
      },
      status: () => ipcRenderer.invoke(DESKTOP_IPC.updatesStatus) as Promise<DesktopUpdatePresentation>,
      open: () => ipcRenderer.invoke(DESKTOP_IPC.updatesOpen) as Promise<void>,
      subscribe(listener) {
        const handle = (_event: Electron.IpcRendererEvent, state: DesktopUpdatePresentation): void => { listener(state) }
        ipcRenderer.on(DESKTOP_IPC.updatesPresentation, handle)
        return () => { ipcRenderer.off(DESKTOP_IPC.updatesPresentation, handle) }
      },
    },
  }
}

if (location.protocol === `${SCHEME}:` && location.hostname === 'app') {
  contextBridge.exposeInMainWorld('deepersonalOnboarding', {
    hasApiKey: () => ipcRenderer.invoke(DESKTOP_IPC.onboardingApiKey) as Promise<boolean>,
    setActive: (active: boolean) => { ipcRenderer.send(DESKTOP_IPC.onboardingActive, active) },
  })
  ipcRenderer.on(DESKTOP_IPC.enterWorkspace, () => {
    const body = document.body
    const previous = body.getAttribute('tabindex')
    body.tabIndex = -1
    body.focus({ preventScroll: true })
    if (previous === null) body.removeAttribute('tabindex')
    else body.setAttribute('tabindex', previous)
  })
  syncWindowsAppearance()
  if (process.platform === 'win32') installMandatoryUpdateOverlay()
  contextBridge.exposeInMainWorld('__DEEPERSONAL_DIRECTORY_PICKER__', {
    pick: () => ipcRenderer.invoke(DESKTOP_IPC.directoryPick) as Promise<string | null>,
  })
  // The composer cites dropped, picked, and pasted files and folders that
  // have a real path as `@path` references instead of uploading them; a
  // File without one (pasted bytes) answers '' and uploads as before.
  contextBridge.exposeInMainWorld('__DEEPERSONAL_HOST_PATHS__', {
    pathFor: (file: File) => webUtils.getPathForFile(file),
  })
  contextBridge.exposeInMainWorld('deepersonalDesktopBoot', {
    ready: () => ipcRenderer.invoke(DESKTOP_IPC.boot) as Promise<unknown>,
    failed: (message: string) => ipcRenderer.invoke(DESKTOP_IPC.bootFailed, message) as Promise<void>,
  })
  contextBridge.exposeInMainWorld('deepersonalPlatform', {
    open: (page: 'usage' | 'top-up', bounds: { x: number; y: number; width: number; height: number }) => ipcRenderer.invoke(PLATFORM_IPC.open, page, bounds),
    setBounds: (bounds: { x: number; y: number; width: number; height: number }) => ipcRenderer.invoke(PLATFORM_IPC.bounds, bounds),
    close: () => ipcRenderer.invoke(PLATFORM_IPC.close),
  })
}

markDocumentPlatform()
syncWindowFullscreen()
syncNativeTheme()
// Main-process IPC also verifies the owning window and top frame.
contextBridge.exposeInMainWorld('deepersonalDesktop', location.protocol === `${SCHEME}:` && location.hostname === 'app' && process.isMainFrame ? createProductApi() : { protocolVersion: 1 })

if (location.protocol === `${SCHEME}:` && location.hostname === 'app') {
  contextBridge.exposeInMainWorld('__DEEPERSONAL_LOCALE__', {
    read: () => ipcRenderer.invoke(DESKTOP_IPC.localeBootstrap),
    onChange: (locale: string) => { ipcRenderer.send(DESKTOP_IPC.localeChanged, locale) },
  })
}
