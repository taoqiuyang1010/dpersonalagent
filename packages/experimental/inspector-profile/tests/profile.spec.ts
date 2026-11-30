/** The optional Developer Tools bundle enables both inspectors, including fetch capture. */

import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { parseEntryYaml } from '@deepersonal/cordis-plugin-include'

describe('Inspector profile bundle', () => {
  it('publishes one layer containing both inspectors and the Statistics view', () => {
    const manifest = JSON.parse(readFileSync(new URL('../package.json', import.meta.url), 'utf8')) as {
      publishConfig: { access: string }
      deepersonal: { bundle: { patch: string } }
      dependencies: Record<string, string>
    }
    expect(manifest.publishConfig.access).toBe('public')
    expect(manifest.deepersonal.bundle.patch).toBe('./deepersonal.patch.yml')
    expect(manifest.dependencies).toEqual({
      '@deepersonal/experimental-client-ui-stats': 'workspace:*',
      '@deepersonal/experimental-inspector': 'workspace:*',
      '@deepersonal/experimental-session-inspector': 'workspace:*',
    })
    expect(parseEntryYaml(readFileSync(new URL(`../${manifest.deepersonal.bundle.patch}`, import.meta.url), 'utf8'))).toEqual([{ insert: [
      {
        id: 'experimental-inspector', name: '@deepersonal/experimental-inspector',
        disabled: false, config: { captureFetch: true },
      },
      { id: 'session-inspector', name: '@deepersonal/experimental-session-inspector' },
      { id: 'client-ui-stats', name: '@deepersonal/experimental-client-ui-stats' },
    ] }])
  })
})
