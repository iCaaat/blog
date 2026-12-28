export function localDateTime(now = new Date()) {
  const pad = value => String(value).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`
}

export function recordId() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 15) | 64
  bytes[8] = (bytes[8] & 63) | 128
  const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('')
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`
}

export const dateTimeText = value => value?.slice(0, 16).replace('T', ' ') || '未记录时间'

// The front and back views crop the same illustration atlas. Region anchors
// are measured in the original image coordinate system.
export const bodyImageViews = {
  front: { x: 20, y: 15, width: 610, height: 1225 },
  back: { x: 630, y: 15, width: 610, height: 1225 },
}

const front = [
  ['HEAD', '头部', 326, 63, 'left'], ['LEFT_EYE', '左眼', 350, 103, 'right'],
  ['RIGHT_EYE', '右眼', 303, 103, 'left'], ['EYES', '双眼', 326, 103, 'left'],
  ['LEFT_EAR', '左耳', 377, 115, 'right'], ['RIGHT_EAR', '右耳', 275, 115, 'left'],
  ['EARS', '双耳', 326, 115, 'right'], ['NOSE', '鼻子', 326, 122, 'left'],
  ['FACE', '面部', 326, 137, 'right'], ['MOUTH', '口腔', 326, 148, 'left'],
  ['ENT', '耳鼻喉', 326, 164, 'right'], ['THROAT', '咽喉', 326, 184, 'right'],
  ['NECK', '颈部', 326, 198, 'left'], ['LEFT_SHOULDER', '左肩', 434, 258, 'right'],
  ['RIGHT_SHOULDER', '右肩', 218, 258, 'left'], ['CHEST', '胸部', 326, 315, 'right'],
  ['STOMACH', '胃部', 326, 414, 'right'], ['ABDOMEN', '腹部', 326, 476, 'left'],
  ['PELVIS', '骨盆', 326, 592, 'right'], ['LEFT_ARM', '左臂', 513, 475, 'right'],
  ['RIGHT_ARM', '右臂', 136, 475, 'left'], ['LEFT_HAND', '左手', 572, 665, 'right'],
  ['RIGHT_HAND', '右手', 75, 665, 'left'], ['LEFT_LEG', '左腿', 377, 865, 'right'],
  ['RIGHT_LEG', '右腿', 270, 865, 'left'], ['LEFT_KNEE', '左膝', 374, 836, 'right'],
  ['RIGHT_KNEE', '右膝', 278, 836, 'left'], ['LEFT_FOOT', '左脚', 383, 1180, 'right'],
  ['RIGHT_FOOT', '右脚', 264, 1180, 'left'],
]
const back = [
  ['HEAD', '后脑', 923, 76, 'left'], ['NECK', '后颈', 923, 195, 'right'],
  ['LEFT_SHOULDER', '左肩', 814, 259, 'left'], ['RIGHT_SHOULDER', '右肩', 1030, 259, 'right'],
  ['UPPER_BACK', '上背', 923, 343, 'left'], ['LOWER_BACK', '腰背', 923, 475, 'right'],
  ['HIP', '臀部', 923, 594, 'left'], ['LEFT_ARM', '左臂', 731, 475, 'left'],
  ['RIGHT_ARM', '右臂', 1114, 475, 'right'], ['LEFT_LEG', '左腿', 865, 865, 'left'],
  ['RIGHT_LEG', '右腿', 977, 865, 'right'], ['LEFT_FOOT', '左脚', 857, 1180, 'left'],
  ['RIGHT_FOOT', '右脚', 978, 1180, 'right'],
]
const general = [
  ['WHOLE_BODY', '全身'],
]

const regions = (view, entries) => entries.map(([id, label, x, y, side]) => ({
  id: `${view.toUpperCase()}_${id}`, label, x, y, side, view,
}))
const generalRegions = general.map(([id, label]) => ({
  id: `GENERAL_${id}`, label, view: 'general',
}))
export const bodyRegions = [...regions('front', front), ...regions('back', back), ...generalRegions]
export const regionLabel = id => bodyRegions.find(region => region.id === id)?.label || id
export const regionDisplayText = id => {
  if (id.startsWith('FRONT_')) return `正面 · ${regionLabel(id)}`
  if (id.startsWith('BACK_')) return `背面 · ${regionLabel(id)}`
  return regionLabel(id)
}
