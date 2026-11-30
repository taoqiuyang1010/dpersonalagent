import { describe, expect, it } from 'vitest'
import type { NpmPackageLock, RegistryIndex } from './benchmark-npm-resolution.ts'
import {
  assertDualDeepersonalInstallLayout,
  assertResolutionWorkBudget,
  buildDualDeepersonalRegistry,
  MAX_RESOLUTION_WORK_UNITS,
} from './verify-npm-install-layout.ts'

function validLayout(): NpmPackageLock {
  return {
    lockfileVersion: 3,
    packages: {
      '': { dependencies: { '@deepersonal/app': '0.2.0', 'deepersonal-previous': 'npm:@deepersonal/app@0.1.0' } },
      'node_modules/@deepersonal/cordis': { version: '4.0.1' },
      'node_modules/@deepersonal/app': {
        version: '0.2.0',
        dependencies: { '@deepersonal/child': '^0.2.0' },
        peerDependencies: { '@deepersonal/cordis': '^4.0.1' },
      },
      'node_modules/@deepersonal/child': {
        version: '0.2.0',
        dependencies: { '@deepersonal/leaf': '^0.2.0' },
      },
      'node_modules/@deepersonal/leaf': { version: '0.2.0' },
      'node_modules/deepersonal-previous': {
        name: '@deepersonal/app',
        version: '0.1.0',
        dependencies: { '@deepersonal/child': '^0.1.0' },
        peerDependencies: { '@deepersonal/cordis': '^4.0.1' },
      },
      'node_modules/deepersonal-previous/node_modules/@deepersonal/child': {
        version: '0.1.0',
        dependencies: { '@deepersonal/leaf': '^0.1.0' },
      },
      'node_modules/deepersonal-previous/node_modules/@deepersonal/leaf': { version: '0.1.0' },
    },
  }
}

describe('npm install layout verifier', () => {
  it('creates two incompatible versions of every DEEPERSONAL package', () => {
    const index: RegistryIndex = new Map([
      ['@deepersonal/app', new Map([['0.1.1-rc.2', {
        name: '@deepersonal/app',
        version: '0.1.1-rc.2',
        dependencies: { '@deepersonal/child': '^0.1.1-rc.2' },
        peerDependencies: { '@deepersonal/cordis': '^4.0.1' },
      }]])],
      ['@deepersonal/child', new Map([['0.1.1-rc.2', {
        name: '@deepersonal/child',
        version: '0.1.1-rc.2',
      }]])],
      ['@deepersonal/cordis', new Map([['4.0.1', {
        name: '@deepersonal/cordis',
        version: '4.0.1',
      }]])],
    ])

    const dual = buildDualDeepersonalRegistry(index, '0.1.1-rc.2')

    expect([...dual.get('@deepersonal/app')?.keys() ?? []]).toEqual(['0.1.0', '0.2.0'])
    expect(dual.get('@deepersonal/app')?.get('0.1.0')).toMatchObject({
      version: '0.1.0',
      dependencies: { '@deepersonal/child': '^0.1.0' },
      peerDependencies: { '@deepersonal/cordis': '^4.0.1' },
    })
    expect(dual.get('@deepersonal/app')?.get('0.2.0')).toMatchObject({
      version: '0.2.0',
      dependencies: { '@deepersonal/child': '^0.2.0' },
    })
    expect(dual.get('@deepersonal/cordis')).toBe(index.get('@deepersonal/cordis'))
  })

  it('accepts isolated DEEPERSONAL releases with one shared Cordis installation', () => {
    expect(assertDualDeepersonalInstallLayout(validLayout())).toEqual({
      deepersonalPackagesPerVersion: 3,
      checkedDeepersonalEdges: 4,
    })
  })

  it.each([
    ['react', 'node_modules/react'],
    ['react-dom', 'node_modules/react-dom'],
    ['react', 'node_modules/deepersonal-previous/node_modules/react'],
    ['react-dom', 'node_modules/deepersonal-previous/node_modules/react-dom'],
  ])('rejects browser runtime %s installed at %s in the DEEPERSONAL-only consumer', (name, path) => {
    const layout = validLayout()
    const packages = { ...layout.packages, [path]: { version: '18.3.1' } }
    expect(() => assertDualDeepersonalInstallLayout({ ...layout, packages })).toThrow(
      `${path}: ${name} is a browser build input`,
    )
  })

  it('rejects an internal edge that crosses release versions', () => {
    const layout = validLayout()
    const packages = { ...layout.packages }
    Reflect.deleteProperty(packages, 'node_modules/deepersonal-previous/node_modules/@deepersonal/leaf')

    expect(() => assertDualDeepersonalInstallLayout({ ...layout, packages })).toThrow(
      'node_modules/deepersonal-previous/node_modules/@deepersonal/child: dependencies '
      + '@deepersonal/leaf resolves to node_modules/@deepersonal/leaf@0.2.0, expected 0.1.0',
    )
  })

  it('rejects a second Cordis installation', () => {
    const layout = validLayout()
    const packages = {
      ...layout.packages,
      'node_modules/deepersonal-previous/node_modules/@deepersonal/cordis': { version: '4.0.1' },
    }

    expect(() => assertDualDeepersonalInstallLayout({ ...layout, packages })).toThrow(
      'expected one shared @deepersonal/cordis',
    )
  })
})

describe('resolution work budget', () => {
  it.each([
    [277, 2524, 699_148],
    [316, 2780, 878_480],
    [316, 2786, 880_376],
    [317, 2786, 883_162],
    [320, 2836, 907_520],
  ])('accepts the measured dual-release graph with %i packages and %i edges', (packages, edges, units) => {
    expect(assertResolutionWorkBudget({ deepersonalPackagesPerVersion: packages, checkedDeepersonalEdges: edges }))
      .toBe(units)
  })

  it('accepts a graph exactly at the budget and rejects one internal edge above it', () => {
    const packages = 320
    const edgesAtBudget = Math.floor(MAX_RESOLUTION_WORK_UNITS / packages)

    expect(packages * edgesAtBudget).toBe(MAX_RESOLUTION_WORK_UNITS)
    expect(assertResolutionWorkBudget({ deepersonalPackagesPerVersion: packages, checkedDeepersonalEdges: edgesAtBudget }))
      .toBe(MAX_RESOLUTION_WORK_UNITS)
    expect(() => assertResolutionWorkBudget({
      deepersonalPackagesPerVersion: packages,
      checkedDeepersonalEdges: edgesAtBudget + 1,
    })).toThrow(`= ${String(MAX_RESOLUTION_WORK_UNITS + packages)} unit(s), budget ${String(MAX_RESOLUTION_WORK_UNITS)} unit(s)`)
  })

  it('accepts the headroom and rejects a runaway graph with its own measured counts', () => {
    expect(assertResolutionWorkBudget({ deepersonalPackagesPerVersion: 350, checkedDeepersonalEdges: 3200 }))
      .toBe(1_120_000)
    expect(() => assertResolutionWorkBudget({ deepersonalPackagesPerVersion: 400, checkedDeepersonalEdges: 3000 }))
      .toThrow(`400 package(s) per release x 3000 internal edge(s) = 1200000 unit(s), budget ${String(MAX_RESOLUTION_WORK_UNITS)} unit(s)`)
  })
})
