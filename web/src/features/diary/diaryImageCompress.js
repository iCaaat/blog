export const COMPRESS_PRESETS = [
  { id: 'standard', label: '标准推荐', hint: '长边 ≤ 1920px', maxEdge: 1920, quality: 0.82 },
  { id: 'high', label: '高清轻压', hint: '长边 ≤ 2560px', maxEdge: 2560, quality: 0.9 },
  { id: 'compact', label: '省空间', hint: '长边 ≤ 1280px', maxEdge: 1280, quality: 0.72 },
  { id: 'original', label: '原图不压缩', hint: '保持原文件', maxEdge: 0, quality: 1 },
]

export function formatBytes(bytes) {
  if (!Number.isFinite(bytes) || bytes < 0) return '0 B'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(bytes < 10240 ? 1 : 0)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

function loadImage(file) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file)
    const img = new Image()
    img.onload = () => {
      URL.revokeObjectURL(url)
      resolve(img)
    }
    img.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('无法读取图片内容'))
    }
    img.src = url
  })
}

function hasTransparency(ctx, width, height) {
  try {
    const { data } = ctx.getImageData(0, 0, width, height)
    for (let i = 3; i < data.length; i += 4) {
      if (data[i] < 255) return true
    }
  } catch {
    return true
  }
  return false
}

function canvasToBlob(canvas, type, quality) {
  return new Promise(resolve => canvas.toBlob(resolve, type, quality))
}

function renamedFile(originalName, mimeType) {
  if (mimeType !== 'image/jpeg') return originalName
  if (/\.jpe?g$/i.test(originalName)) return originalName
  return originalName.replace(/\.[^.]+$/, '') + '.jpg'
}

export async function compressDiaryImage(file, presetId = 'standard') {
  const preset = COMPRESS_PRESETS.find(item => item.id === presetId) || COMPRESS_PRESETS[0]
  if (file.type === 'image/gif' || preset.id === 'original') {
    let width = 0
    let height = 0
    try {
      const img = await loadImage(file)
      width = img.naturalWidth
      height = img.naturalHeight
    } catch {}
    return {
      file,
      width,
      height,
      originalWidth: width,
      originalHeight: height,
      originalSize: file.size,
      size: file.size,
      compressed: false,
      reason: file.type === 'image/gif' ? 'gif' : 'original',
    }
  }

  const img = await loadImage(file)
  const originalWidth = img.naturalWidth
  const originalHeight = img.naturalHeight
  const longEdge = Math.max(originalWidth, originalHeight)
  const scale = preset.maxEdge > 0 && longEdge > preset.maxEdge ? preset.maxEdge / longEdge : 1
  const targetWidth = Math.max(1, Math.round(originalWidth * scale))
  const targetHeight = Math.max(1, Math.round(originalHeight * scale))
  const resized = scale < 1

  const canvas = document.createElement('canvas')
  canvas.width = targetWidth
  canvas.height = targetHeight
  const ctx = canvas.getContext('2d')
  if (!ctx) {
    return {
      file,
      width: originalWidth,
      height: originalHeight,
      originalWidth,
      originalHeight,
      originalSize: file.size,
      size: file.size,
      compressed: false,
      reason: 'kept-original',
    }
  }
  ctx.imageSmoothingEnabled = true
  ctx.imageSmoothingQuality = 'high'

  let outputType = 'image/jpeg'
  if (file.type === 'image/png') {
    ctx.drawImage(img, 0, 0, targetWidth, targetHeight)
    if (hasTransparency(ctx, targetWidth, targetHeight)) {
      outputType = 'image/png'
    } else {
      ctx.globalCompositeOperation = 'destination-over'
      ctx.fillStyle = '#ffffff'
      ctx.fillRect(0, 0, targetWidth, targetHeight)
      ctx.globalCompositeOperation = 'source-over'
    }
  } else {
    ctx.fillStyle = '#ffffff'
    ctx.fillRect(0, 0, targetWidth, targetHeight)
    ctx.drawImage(img, 0, 0, targetWidth, targetHeight)
  }

  const blob = await canvasToBlob(canvas, outputType, outputType === 'image/jpeg' ? preset.quality : undefined)
  if (!blob || (blob.size >= file.size && !resized)) {
    return {
      file,
      width: originalWidth,
      height: originalHeight,
      originalWidth,
      originalHeight,
      originalSize: file.size,
      size: file.size,
      compressed: false,
      reason: 'kept-original',
    }
  }

  const resultFile = new File([blob], renamedFile(file.name, outputType), {
    type: outputType,
    lastModified: file.lastModified,
  })
  return {
    file: resultFile,
    width: targetWidth,
    height: targetHeight,
    originalWidth,
    originalHeight,
    originalSize: file.size,
    size: resultFile.size,
    compressed: true,
    reason: 'compressed',
  }
}
