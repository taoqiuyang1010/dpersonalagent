import type { IconProps } from './icons/props.ts'

/** Display options for the official brand wordmark. */
export interface BrandWordmarkProps extends IconProps {
  /** Whether to include the leading D mark; defaults to true. */
  includeMark?: boolean | undefined
}

/**
 * Render the Deepersonal wordmark.
 * @param props.size - height in px (default 24; width follows the selected artwork).
 * @param props.className - extra class for layout placement.
 * @param props.includeMark - whether to include the leading D mark.
 * @returns the wordmark svg (aria-hidden decorative brand art).
 */
export function BrandWordmark({ size = 24, className, includeMark = true }: BrandWordmarkProps) {
  const width = includeMark ? 182 : 156
  return (
    <svg
      width={(size * width) / 24}
      height={size}
      className={className}
      viewBox={includeMark ? '0 0 182 24' : '26 0 156 24'}
      fill="none"
      aria-hidden="true"
    >
      {includeMark && (
        <>
          <rect x="1" y="1" width="22" height="22" rx="5.5" fill="currentColor" />
          <text x="12" y="17" textAnchor="middle" fontFamily="Segoe UI, Arial, sans-serif" fontSize="13" fontWeight="700" fill="#ffffff">D</text>
        </>
      )}
      <text x="26" y="18" fill="currentColor" fontFamily="Montserrat, Segoe UI, Arial, sans-serif" fontSize="17" fontWeight="600" letterSpacing="-0.4">Deepersonal</text>
    </svg>
  )
}
