export function diaryIndex(examples, published) {
  const byDate = new Map(examples.map(entry => [entry.date, entry]))
  for (const entry of published) byDate.set(entry.date, entry)
  return [...byDate.values()].sort((a, b) => b.date.localeCompare(a.date))
}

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

export function readingEntry({ date, title, body, notes = [] }) {
  return { date, title, paragraphs: paragraphs(body),
    notes: notes.map(note => ({ time: note.time, paragraphs: paragraphs(note.body) })) }
}
