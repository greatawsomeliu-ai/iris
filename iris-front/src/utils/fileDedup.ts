/** Local identity for composer / attachment list dedup (not a content hash). */
export function localFileKey(file: {
  name: string
  size: number
  lastModified?: number
}): string {
  const name = (file.name || '').trim().toLowerCase()
  const size = Number(file.size) || 0
  const modified = Number(file.lastModified) || 0
  return `${name}::${size}::${modified}`
}

export function sameLocalFile(
  a: { name: string; size: number; lastModified?: number },
  b: { name: string; size: number; lastModified?: number },
): boolean {
  return localFileKey(a) === localFileKey(b)
}