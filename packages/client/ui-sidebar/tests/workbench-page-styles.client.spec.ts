/** Workbench page contracts for the native window strip. */
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

const css = readFileSync(fileURLToPath(new URL('../src/client/WorkbenchPage.module.css', import.meta.url)), 'utf8')

/**
 * Declarations of one exact selector, keyed by property.
 * @param selector - exact selector text.
 * @returns the normalized declarations, or undefined when absent.
 */
function declarations(selector: string): Map<string, string> | undefined {
  const withoutComments = css.replace(/\/\*[\s\S]*?\*\//g, ' ')
  for (const [, selectorList = '', body = ''] of withoutComments.matchAll(/([^{}]+)\{([^{}]*)\}/g)) {
    if (!selectorList.split(',').map(value => value.trim()).includes(selector)) continue
    const found = new Map<string, string>()
    for (const part of body.split(';')) {
      const colon = part.indexOf(':')
      if (colon === -1) continue
      found.set(part.slice(0, colon).trim(), part.slice(colon + 1).trim().replace(/\s+/g, ' '))
    }
    return found
  }
  return undefined
}

describe('WorkbenchPage.module.css', () => {
  it('starts below the reserved window strip so its topbar clears the native caption buttons', () => {
    const root = declarations('.root')
    expect(root?.get('position')).toBe('fixed')
    expect(root?.get('top')).toBe('var(--deepersonal-frame-top-clearance, 0px)')
    // An inset shorthand would reset `top` and put the page back under the caption.
    expect(root?.has('inset')).toBe(false)
  })

  it('keeps the page clear of the sidebar column and does not capture window drags', () => {
    const root = declarations('.root')
    // The frame publishes this width on every platform; the Windows-only name
    // would fall back to 260px on macOS and the web.
    expect(root?.get('left')).toBe('var(--deepersonal-frame-sidebar-width, 260px)')
    expect(css).not.toContain('--deepersonal-windows-sidebar-width')
    expect(root?.get('right')).toBe('0')
    expect(root?.get('bottom')).toBe('0')
    expect(root?.get('-webkit-app-region')).toBe('no-drag')
  })
})
