/**
 * Test-only client roster of the assembled viewer page.
 *
 * A served viewer page is the owner's own Web shell with the owner's client plugins; this roster is the
 * subset the viewer page specs need: the wire plugin, the Gateway, remote access, the Session/Workspace controllers,
 * Session status, the menu service, presentation plugins, and the Liveshare `./client` face, which mounts the viewer
 * surfaces when the carrier names a share. Every row is the package's own `/client` face registered as a module-table
 * factory. It must be imported only after {@link prepareViewerRemoteFaces} answered the generated
 * `/remote` faces these plugins import.
 *
 * @module @deepersonal/experimental-liveshare/tests/viewer-page-roster
 */

import * as apiGateway from '@deepersonal/api-gateway/client'
import * as apiRemoteAccess from '@deepersonal/api-remote-access/client'
import * as apiRemotes from '@deepersonal/api-remotes/client'
import * as apiSessionController from '@deepersonal/api-session-controller/client'
import * as apiWorkspaceController from '@deepersonal/api-workspace-controller/client'
import * as clientConnection from '@deepersonal/client-connection/client'
import * as clientFileUpload from '@deepersonal/client-file-upload/client'
import * as clientLocale from '@deepersonal/client-locale/client'
import * as clientModules from '@deepersonal/client-modules/client'
import * as clientResources from '@deepersonal/client-resources/client'
import * as clientShortcuts from '@deepersonal/client-shortcuts/client'
import * as uiAttachment from '@deepersonal/client-ui-attachment/client'
import * as uiChat from '@deepersonal/client-ui-chat/client'
import * as uiContextMenu from '@deepersonal/client-ui-context-menu/client'
import * as uiConversation from '@deepersonal/client-ui-conversation/client'
import * as uiDeliverables from '@deepersonal/client-ui-deliverables/client'
import * as uiFileDrag from '@deepersonal/client-ui-file-drag/client'
import * as uiLayout from '@deepersonal/client-ui-layout/client'
import * as uiRenderer from '@deepersonal/client-ui-renderer/client'
import * as uiSession from '@deepersonal/client-ui-session/client'
import * as uiSessionStatus from '@deepersonal/client-ui-session-status/client'
import * as uiSettings from '@deepersonal/client-ui-settings/client'
import * as uiSidebar from '@deepersonal/client-ui-sidebar/client'
import * as uiSidebarRight from '@deepersonal/client-ui-sidebar-right/client'
import * as uiTheme from '@deepersonal/client-ui-theme/client'
import * as uiTool from '@deepersonal/client-ui-tool/client'
import * as uiTrajectory from '@deepersonal/client-ui-trajectory/client'
import * as uiWorkspace from '@deepersonal/client-ui-workspace/client'
import * as typertRegistry from '@deepersonal/typert-registry/client'
import * as liveshare from '../src/client/index.ts'

/** One module-table row: the entry id the Loader creates, and that plugin's client exports. */
export interface ViewerPageRosterRow {
  readonly id: string
  readonly exports: Readonly<Record<string, unknown>>
}

/** Entry id of the module-system bootstrap whose exports the facade hands to the module system. */
export const VIEWER_PAGE_BOOTSTRAP_ID = '@deepersonal/client-modules'

/** The viewer page roster; Cordis composes these entries by service injection, so order is irrelevant. */
export const VIEWER_PAGE_ROSTER: readonly ViewerPageRosterRow[] = [
  { id: '@deepersonal/typert-registry', exports: typertRegistry },
  { id: '@deepersonal/experimental-liveshare', exports: liveshare },
  { id: VIEWER_PAGE_BOOTSTRAP_ID, exports: clientModules },
  { id: '@deepersonal/client-connection', exports: clientConnection },
  { id: '@deepersonal/api-gateway', exports: apiGateway },
  { id: '@deepersonal/api-remote-access', exports: apiRemoteAccess },
  { id: '@deepersonal/api-remotes', exports: apiRemotes },
  { id: '@deepersonal/api-session-controller', exports: apiSessionController },
  { id: '@deepersonal/api-workspace-controller', exports: apiWorkspaceController },
  { id: '@deepersonal/client-file-upload', exports: clientFileUpload },
  { id: '@deepersonal/client-locale', exports: clientLocale },
  { id: '@deepersonal/client-resources', exports: clientResources },
  { id: '@deepersonal/client-shortcuts', exports: clientShortcuts },
  { id: '@deepersonal/client-ui-renderer', exports: uiRenderer },
  { id: '@deepersonal/client-ui-theme', exports: uiTheme },
  { id: '@deepersonal/client-ui-settings', exports: uiSettings },
  { id: '@deepersonal/client-ui-layout', exports: uiLayout },
  { id: '@deepersonal/client-ui-session', exports: uiSession },
  { id: '@deepersonal/client-ui-session-status', exports: uiSessionStatus },
  { id: '@deepersonal/client-ui-sidebar', exports: uiSidebar },
  { id: '@deepersonal/client-ui-conversation', exports: uiConversation },
  { id: '@deepersonal/client-ui-chat', exports: uiChat },
  { id: '@deepersonal/client-ui-context-menu', exports: uiContextMenu },
  { id: '@deepersonal/client-ui-tool', exports: uiTool },
  { id: '@deepersonal/client-ui-attachment', exports: uiAttachment },
  { id: '@deepersonal/client-ui-file-drag', exports: uiFileDrag },
  { id: '@deepersonal/client-ui-sidebar-right', exports: uiSidebarRight },
  { id: '@deepersonal/client-ui-trajectory', exports: uiTrajectory },
  { id: '@deepersonal/client-ui-deliverables', exports: uiDeliverables },
  { id: '@deepersonal/client-ui-workspace', exports: uiWorkspace },
]
