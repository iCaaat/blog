/**
 * Tracks pointer coordinates across a container of `.aurora-card` or `.spotlight-card`
 * elements so cards naturally catch subtle border light and radial surface glow.
 */
export function handleSpotlightMove(event) {
  const container = event.currentTarget
  if (!container) return
  const cards = container.querySelectorAll('.aurora-card, .spotlight-card')
  for (const card of cards) {
    const rect = card.getBoundingClientRect()
    card.style.setProperty('--mx', `${Math.round(event.clientX - rect.left)}px`)
    card.style.setProperty('--my', `${Math.round(event.clientY - rect.top)}px`)
  }
}
