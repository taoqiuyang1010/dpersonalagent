/**
 * Public package manifest and plugin display types, with no runtime exports.
 * @module @deepersonal/package-manifest
 */

export type {
  ClientModuleStylesheetDescriptor,
  ClientModuleStyleContext,
  ClientModuleMeta,
  ClientModuleMetaFactory,
  ClientBundleRequire,
  ClientModuleFactory,
  DeepersonalClientModuleManifest,
} from './client-module.ts'

export type {
  DeepersonalBundleManifest,
  DeepersonalClientManifest,
  DeepersonalEnginesManifest,
  DeepersonalManifest,
  DeepersonalPackageManifest,
  DeepersonalProfileManifest,
  LocalizedText,
  PluginLocalizedMeta,
} from './types.ts'
