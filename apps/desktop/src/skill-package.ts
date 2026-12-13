/** Build a store-only ZIP package from one SKILL.md so the import endpoint sees the archive form it accepts. */

const LOCAL_HEADER = 0x04034b50
const CENTRAL_HEADER = 0x02014b50
const END_RECORD = 0x06054b50

const CRC_TABLE = ((): Uint32Array => {
  const table = new Uint32Array(256)
  for (let index = 0; index < 256; index += 1) {
    let value = index
    for (let bit = 0; bit < 8; bit += 1) value = (value & 1) === 1 ? 0xEDB88320 ^ (value >>> 1) : value >>> 1
    table[index] = value >>> 0
  }
  return table
})()

/**
 * Compute the CRC-32 a ZIP entry stores.
 * @param bytes the entry content
 * @returns the unsigned checksum
 */
function crc32(bytes: Uint8Array): number {
  let value = 0xFFFFFFFF
  for (const byte of bytes) value = (CRC_TABLE[(value ^ byte) & 0xFF] ?? 0) ^ (value >>> 8)
  return (value ^ 0xFFFFFFFF) >>> 0
}

/** Encode a file name as UTF-8 bytes. */
function nameBytes(name: string): Uint8Array {
  return new TextEncoder().encode(name)
}

/** Encode the ZIP MS-DOS date for noon on 1980-01-01, the format's earliest valid stamp. */
const DOS_TIME = 12 << 11
const DOS_DATE = (0 << 9) | (1 << 5) | 1

/**
 * Package one markdown SKILL as `<directory>/SKILL.md` inside a ZIP archive,
 * matching the archive layout the import endpoint accepts.
 * @param directory the skill directory inside the archive
 * @param fileName the markdown file name inside that directory
 * @param bytes the markdown content
 * @returns the archive bytes
 */
export function zipSkillPackage(directory: string, fileName: string, bytes: Uint8Array): Uint8Array {
  const entryName = nameBytes(directory === '' ? fileName : `${directory}/${fileName}`)
  const crc = crc32(bytes)
  const size = bytes.byteLength
  const local = new Uint8Array(30 + entryName.byteLength)
  const localView = new DataView(local.buffer)
  localView.setUint32(0, LOCAL_HEADER, true)
  localView.setUint16(4, 20, true)
  localView.setUint16(6, 0, true)
  localView.setUint16(8, 0, true)
  localView.setUint16(10, DOS_TIME, true)
  localView.setUint16(12, DOS_DATE, true)
  localView.setUint32(14, crc, true)
  localView.setUint32(18, size, true)
  localView.setUint32(22, size, true)
  localView.setUint16(26, entryName.byteLength, true)
  localView.setUint16(28, 0, true)
  local.set(entryName, 30)

  const central = new Uint8Array(46 + entryName.byteLength)
  const centralView = new DataView(central.buffer)
  centralView.setUint32(0, CENTRAL_HEADER, true)
  centralView.setUint16(4, 20, true)
  centralView.setUint16(6, 20, true)
  centralView.setUint16(8, 0, true)
  centralView.setUint16(10, 0, true)
  centralView.setUint16(12, DOS_TIME, true)
  centralView.setUint16(14, DOS_DATE, true)
  centralView.setUint32(16, crc, true)
  centralView.setUint32(20, size, true)
  centralView.setUint32(24, size, true)
  centralView.setUint16(28, entryName.byteLength, true)
  centralView.setUint16(30, 0, true)
  centralView.setUint16(32, 0, true)
  centralView.setUint16(34, 0, true)
  centralView.setUint16(36, 0, true)
  centralView.setUint32(38, 0, true)
  centralView.setUint32(42, 0, true)
  central.set(entryName, 46)

  const end = new Uint8Array(22)
  const endView = new DataView(end.buffer)
  endView.setUint32(0, END_RECORD, true)
  endView.setUint16(4, 0, true)
  endView.setUint16(6, 0, true)
  endView.setUint16(8, 1, true)
  endView.setUint16(10, 1, true)
  endView.setUint32(12, central.byteLength, true)
  endView.setUint32(16, local.byteLength + size, true)
  endView.setUint16(20, 0, true)

  const archive = new Uint8Array(local.byteLength + size + central.byteLength + end.byteLength)
  archive.set(local, 0)
  archive.set(bytes, local.byteLength)
  archive.set(central, local.byteLength + size)
  archive.set(end, local.byteLength + size + central.byteLength)
  return archive
}
