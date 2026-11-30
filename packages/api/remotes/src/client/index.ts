/** Platform-neutral assembly of generated Host Remote contributions. */

import type { Context } from '@deepersonal/cordis'
import productAnalyticsRemote from '@deepersonal/client-product-analytics/remote'
export type {} from '@deepersonal/client-product-analytics/remote'
import agentPresetsRemote from '@deepersonal/agent-preset-registry/remote'
import userQuestionsRemote from '@deepersonal/user-questions/remote'
import commandsRemote from '@deepersonal/commands/remote'
import agentTeamsRemote from '@deepersonal/agent-team/remote'
export type {} from '@deepersonal/agent-team/remote'
import accountRemote from '@deepersonal/deepseek-account/remote'
import settingsControllerRemote from '@deepersonal/api-settings-controller/remote'
import officeKitRemote from '@deepersonal/office-kit/remote'
import goalsRemote from '@deepersonal/goal/remote'
import scheduleRemote from '@deepersonal/schedule/remote'
import llmRemote from '@deepersonal/llm/remote'
import dynamicRemote from '@deepersonal/cordis-host-runner/remote'
import pluginManagerRemote from '@deepersonal/plugin-manager/remote'
import mcpManagerRemote from '@deepersonal/mcp-manager/remote'
import toolResultsRemote from '@deepersonal/client-ui-trajectory/remote'
import pluginRegistryProbeRemote from '@deepersonal/client-ui-plugin-manager/remote'
import connectorAccountsRemote from '@deepersonal/client-ui-connector-account/remote'
import pluginMarketRemote from '@deepersonal/plugin-market/remote'
import actionCardsRemote from '@deepersonal/action-cards/remote'
import pluginRecommendationsRemote from '@deepersonal/plugin-recommendations/remote'
import pluginInventoryRemote from '@deepersonal/host-plugin-inventory/remote'
import messageFeedbackRemote from '@deepersonal/message-feedback/remote'
import permissionPresetsRemote from '@deepersonal/permission-presets/remote'
import sessionFeedbackRemote from '@deepersonal/command-feedback/remote'
import fileUploadsRemote from '@deepersonal/client-file-upload/remote'
import sessionReferencesRemote from '@deepersonal/session-reference/remote'
import subagentsRemote from '@deepersonal/subagent/remote'
import sessionStatusRemote from '@deepersonal/client-ui-session-status/remote'
export type {} from '@deepersonal/client-ui-session-status/remote'
import sessionRemote from '@deepersonal/api-session-controller/remote'
import jobRemote from '@deepersonal/api-job-controller/remote'
import workspaceRemote from '@deepersonal/api-workspace-controller/remote'
import terminalRemote from '@deepersonal/api-terminal-controller/remote'
import workspaceFilesRemote from '@deepersonal/api-workspace-files/remote'
import webRemote from '@deepersonal/web/remote'
import type { ClientRemote } from '@deepersonal/api-gateway/client'

export type { ClientRemote } from '@deepersonal/api-gateway/client'
export type {
  BundleDetail, BundleInfo, BundleRowInfo, ChangeResult, IncompatiblePlugin, InspectOptions, InstallBundleOptions, InstallSpecKind,
  ManagementError, PackageResult,
  PluginChange, PluginEntryId, PluginInfo, PluginInspectProblem, PluginInstallCancellation, PluginInstallFailureKind,
  PluginInstallLogChunk, PluginInstallProgress, PluginInstallRequestId, PluginRegistries, PluginSpecInspection,
  PluginUpdateProgress, PluginUpdateResult, PluginUpdateStep, PluginVersion, PluginVersionList, RegistryAttempt,
  ReadOnlyReason, Registry, RestartReason,
} from '@deepersonal/plugin-manager/types'
export type { McpManagedServerStatus, McpManagedServerView } from '@deepersonal/mcp-manager/types'
export type {} from '@deepersonal/plugin-manager/remote'
export type {} from '@deepersonal/mcp-manager/remote'
export type {} from '@deepersonal/client-ui-plugin-manager/remote'
export type {} from '@deepersonal/client-ui-connector-account/remote'
export type {} from '@deepersonal/client-ui-trajectory/remote'
export type {} from '@deepersonal/plugin-market/remote'
export type {} from '@deepersonal/action-cards/remote'
export type {} from '@deepersonal/plugin-recommendations/remote'
export type {
  MarketCompatibility, MarketIndexSummary, MarketInstallation, MarketInstallationStatus, MarketListingEntry, MarketListingVersion,
  MarketQuery, MarketSearchResult, MarketSort, PluginDetail, PluginDetailDocumentId, PluginDetailOrigin,
} from '@deepersonal/plugin-market/types'
export type { PluginInventorySnapshot } from '@deepersonal/host-plugin-inventory/types'
export type {} from '@deepersonal/agent-preset-registry/remote'
export type {} from '@deepersonal/user-questions/remote'
export type {} from '@deepersonal/commands/remote'
export type {} from '@deepersonal/web/remote'
export type {} from '@deepersonal/api-settings-controller/remote'
export type {} from '@deepersonal/deepseek-account/remote'
export type {} from '@deepersonal/goal/remote'
export type {} from '@deepersonal/schedule/remote'
export type {} from '@deepersonal/office-kit/remote'
export type {} from '@deepersonal/llm/remote'
export type {} from '@deepersonal/host-plugin-inventory/remote'
export type {} from '@deepersonal/message-feedback/remote'
export type {} from '@deepersonal/permission-presets/remote'
export type {} from '@deepersonal/command-feedback/remote'
export type {} from '@deepersonal/client-file-upload/remote'
export type {} from '@deepersonal/session-reference/remote'
export type {} from '@deepersonal/subagent/remote'
export type * from '@deepersonal/subagent/client'
export type {} from '@deepersonal/api-session-controller/remote'
export type * from '@deepersonal/api-session-controller/types'
export type {} from '@deepersonal/api-job-controller/remote'
export type * from '@deepersonal/api-job-controller/types'
export type {} from '@deepersonal/api-workspace-controller/remote'
export type * from '@deepersonal/api-workspace-controller/types'
export type {} from '@deepersonal/api-workspace-files/remote'
export type * from '@deepersonal/api-workspace-files/types'
export type {} from '@deepersonal/api-terminal-controller/remote'
export type * from '@deepersonal/api-terminal-controller/types'
// The forwarded-event allowlist's selection seat: without it in the consumer's
// compilation face `TypertRemoteEvent` is `never` and every `$on` call fails.
export type { ApiRemoteForwardedEvent } from '../types.ts'
// The owner packages' client-safe `./types` exports supply the `Events`
// signatures `$on` hands to a listener, so a consumer reads the very
// declaration the Host emits rather than a flattened restatement of it.
export type {} from '@deepersonal/commands/types'
export type {} from '@deepersonal/web/types'
export type {} from '@deepersonal/cordis-host-runner/types'
export type {} from '@deepersonal/credentials/types'
export type {} from '@deepersonal/llm/types'
export type {} from '@deepersonal/agent-preset-registry/types'
export type {} from '@deepersonal/permission-presets/types'
export type {} from '@deepersonal/settings/types'
export type {} from '@deepersonal/user-approval/types'
export type {} from '@deepersonal/user-questions/types'
export type {} from '@deepersonal/api-session-controller/types'

/**
 * The carrier's Client-facing types, re-exported so a business package names one
 * assembly package instead of both this facade and the Connection plugin. Type-only:
 * the carrier's runtime values stay behind their own module edge.
 */
export type {
  ConnectionHandle, ConnectionSinks, ContentBlock,
  MessageId,
  RpcId, RpcRequest, RpcResponse, RpcResult, SessionId,
  StreamChunk,
} from '@deepersonal/client-connection/client'
export type {} from '@deepersonal/api-gateway/client'
export type {} from '@deepersonal/cordis-host-runner/remote'

// The payload vocabulary of the selected namespaces, re-exported so a Client
// contribution can name what it sends and receives without importing a Host
// package: this assembly is the one place both planes legitimately meet.
export type {
  ApprovalRequestId,
  CordisHalfState,
  CordisDynamicPackageId,
  CordisDynamicPluginId,
  CordisDynamicPluginRunId,
  CordisDynamicRunMode,
  CordisInspectMethodManifest,
  CordisInspectPlatform,
  CordisInspectProviderManifest,
  CordisInspectProviderView,
  CordisInspectQueryRequest,
  CordisInspectQueryResolution,
  CordisInspectQueryResolved,
  CordisInspectRequestId,
  CordisInspectResolveAck,
  CordisRunDiagnostic,
  CordisRunStatus,
  DynamicCordisClientSource,
  DynamicCordisHostHalfResult,
  DynamicCordisInventoryRow,
  DynamicCordisInvokeResult,
  DynamicCordisPackage,
  DynamicCordisRequestResolved,
  DynamicCordisResolveAck,
  DynamicCordisRetracted,
  DynamicCordisRunRequest,
  DynamicCordisRunResolution,
  DynamicCordisRunAttempt,
  DynamicCordisRunResponse,
  DynamicCordisStopResponse,
  DynamicCordisUndefineReceipt,
  RequestRunOutcome,
} from '@deepersonal/cordis-host-runner/types'
// Credential state vocabulary for the credentials namespace (values never ride it).
export type { CredentialInfo } from '@deepersonal/credentials/types'
// Redacted namespace vocabulary for the settings namespace (secrets never ride
// it). It travels with its seam, whose `./types` the Client face already reads.
export type {
  SettingsDescribeValue, SettingsNamespaceView, SettingsPathOpView, SettingsSecretView,
} from '@deepersonal/settings/types'
// Provider registry and discovery vocabulary for the llm namespace.
export type {
  LlmConfigurableProvider, LlmDiscoveredModel,
  LlmModelDiscoveryRequest, LlmNativeAuth, LlmProviderInfo,
} from '@deepersonal/llm/types'
// Reference-discovery result vocabulary for the fileReferences and
// sessionReferenceResolver namespaces.
export type { FileReferenceCandidate } from '@deepersonal/file-reference/types'
export type { SessionReferenceMentionCandidate } from '@deepersonal/session-reference/types'

// The Remote failure vocabulary, re-exported so business packages keep naming
// this assembly alone. Types only: a value export would make spec imports load
// this module's owner /remote artifacts; specs take RemoteError from
// deepersonal-client-test-runtime instead.
export type {
  RemoteErrorCode, RemoteErrorDetailsMap, RemoteFailure, RemoteResult,
} from '@deepersonal/typert-protocol'
export type { RemoteHostFacts } from '@deepersonal/api-gateway/client'

declare module '@deepersonal/cordis' {
  interface Context {
    /** Generated Remote namespaces selected by this Client assembly. */
    remote: ClientRemote
  }
}

/** Required service: the typed Client Remote contribution mount. */
export const inject = ['remote']

/**
 * Mount the Host capabilities explicitly selected for this Client assembly.
 * @param ctx - Client Cordis root carrying the typed API service.
 * @returns disposer after every selected Remote namespace is ready.
 */
export async function apply(ctx: Context): Promise<() => Promise<void>> {
  const disposers: Array<() => Promise<void>> = []
  try {
    for (const contribution of [
      productAnalyticsRemote, agentPresetsRemote, commandsRemote, agentTeamsRemote, settingsControllerRemote, accountRemote,
      goalsRemote, llmRemote, dynamicRemote, scheduleRemote,
      pluginInventoryRemote, pluginManagerRemote, mcpManagerRemote, pluginMarketRemote, pluginRegistryProbeRemote,
      connectorAccountsRemote,
      toolResultsRemote,
      messageFeedbackRemote, sessionFeedbackRemote,
      fileUploadsRemote, sessionReferencesRemote,
      permissionPresetsRemote, subagentsRemote, sessionRemote, sessionStatusRemote, jobRemote,
      workspaceRemote, workspaceFilesRemote, terminalRemote,
      officeKitRemote, userQuestionsRemote, webRemote, actionCardsRemote, pluginRecommendationsRemote,
    ]) {
      disposers.push(await ctx.remote.$mount(contribution))
    }
  } catch (error) {
    for (const dispose of disposers.reverse()) await dispose()
    throw error
  }
  // Unwound in reverse mount order, so a namespace never outlives one mounted
  // after it.
  return async () => {
    for (const dispose of disposers.reverse()) await dispose()
  }
}
