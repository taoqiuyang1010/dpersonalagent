import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { afterEach, describe, expect, it } from 'vitest'
import { inspectDeepersonalPackageLicenses } from './verify-deepersonal-package-licenses.ts'

const roots: string[] = []

afterEach(() => {
  for (const root of roots.splice(0)) rmSync(root, { recursive: true, force: true })
})

function writeManifest(root: string, file: string, manifest: Record<string, unknown>): void {
  const path = join(root, file)
  mkdirSync(dirname(path), { recursive: true })
  writeFileSync(path, `${JSON.stringify(manifest, null, 2)}\n`)
}

function createWorkspace(): string {
  const root = mkdtempSync(join(tmpdir(), 'deepersonal-package-licenses-'))
  roots.push(root)
  writeManifest(root, 'package.json', {
    name: '@deepersonal/root',
    license: 'MIT',
    workspaces: ['apps/*', 'packages/*/*', 'vendor/*'],
  })
  return root
}

describe('DEEPERSONAL package license gate', () => {
  it('checks root, unhyphenated CLI, and deepersonal-prefixed package names while ignoring other families', () => {
    const root = createWorkspace()
    writeManifest(root, 'apps/cli/package.json', { name: '@deepersonal/app', license: 'MIT' })
    writeManifest(root, 'packages/core/agent/package.json', {
      name: '@deepersonal/agent',
      license: 'BSD-3-Clause',
    })
    writeManifest(root, 'vendor/cordis/package.json', {
      name: '@deepersonal/cordis',
      license: 'BSD-3-Clause',
    })

    expect(inspectDeepersonalPackageLicenses(root)).toEqual({
      packageCount: 3,
      failures: [
        'packages/core/agent/package.json: @deepersonal/agent must declare "license": "MIT"; found "BSD-3-Clause".',
      ],
    })
  })

  it('rejects a missing license declaration', () => {
    const root = createWorkspace()
    writeManifest(root, 'packages/core/agent/package.json', { name: '@deepersonal/agent' })

    expect(inspectDeepersonalPackageLicenses(root).failures).toEqual([
      'packages/core/agent/package.json: @deepersonal/agent must declare "license": "MIT"; found undefined.',
    ])
  })
})
