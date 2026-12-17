export function diaryMonths(entries) {
  const months = new Map()
  for (const entry of entries) {
    const month = entry.date.slice(0, 7)
    if (!months.has(month)) months.set(month, [])
    months.get(month).push(entry)
  }
  return months
}

function paragraphs(body) {
  return body.split(/\r?\n\s*\r?\n/).filter(p => p.trim())
}

const effects = ['sun', 'cloud', 'fog', 'rain', 'snow']

export function readingEntry({ date, title, body, notes = [], weatherEffect, weather }) {
  return { date, title, paragraphs: paragraphs(body),
    weatherEffect: effects.includes(weatherEffect) ? weatherEffect : null,
    weather: weather ?? null,
    notes: notes.map(note => ({ time: note.time, paragraphs: paragraphs(note.body) })) }
}
