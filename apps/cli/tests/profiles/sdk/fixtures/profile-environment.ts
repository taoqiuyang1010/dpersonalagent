import { join } from 'node:path'
import { clearAmbientProxyEnv } from '../../../../../../scripts/test-proxy-environment.ts'

/** Isolate SDK profile processes from ambient profile, runtime and Node loader settings. */
export function profileEnvironment(root: string, baseUrl: string): NodeJS.ProcessEnv {
  const env = Object.fromEntries(Object.entries(process.env).filter(([key]) => !key.startsWith('DEEPERSONAL_')))
  Object.assign(env, {
    DEEPERSONAL_PERMISSION_MODE: 'danger-full-access', DEEPERSONAL_TELEMETRY_DISABLED: '1',
    DEEPERSONAL_AGENTS_HOME: join(root, 'agents'), DEEPERSONAL_PRIMARY_RUNTIME: '',
    DEEPERSONAL_DEEPSEEK_API_KEY: 'keyless-profile-test', DEEPERSONAL_DEEPSEEK_BASE_URL: baseUrl,
    NODE_OPTIONS: '', NODE_PATH: '',
  })
  clearAmbientProxyEnv(env)
  return env
}
