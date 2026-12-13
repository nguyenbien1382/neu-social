const THUMB_SIZE = 240;

const ALPHA_TYPES = new Set(['image/png', 'image/webp']);

// Small preview of a local image, so full-size photos aren't decoded and held in memory just for a thumbnail
export async function makeThumbnail(file) {
  const bitmap = await createImageBitmap(file);
  try {
    const scale = Math.min(1, THUMB_SIZE / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement('canvas');
    canvas.width = Math.max(1, Math.round(bitmap.width * scale));
    canvas.height = Math.max(1, Math.round(bitmap.height * scale));
    canvas.getContext('2d').drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    const type = ALPHA_TYPES.has(file.type) ? 'image/png' : 'image/jpeg';
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, type, 0.8));
    if (!blob) throw new Error('Failed to encode thumbnail');
    return URL.createObjectURL(blob);
  } finally {
    bitmap.close();
  }
}

// Scales an image down so its longest side is at most maxSize; smaller images and GIFs are returned unchanged
export async function shrinkImage(file, maxSize) {
  if (file.type === 'image/gif') return file;       // drawing to a canvas would drop the animation
  const bitmap = await createImageBitmap(file);
  try {
    const scale = Math.min(1, maxSize / Math.max(bitmap.width, bitmap.height));
    if (scale === 1) return file;
    const canvas = document.createElement('canvas');
    canvas.width = Math.max(1, Math.round(bitmap.width * scale));
    canvas.height = Math.max(1, Math.round(bitmap.height * scale));
    canvas.getContext('2d').drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    const type = ALPHA_TYPES.has(file.type) ? file.type : 'image/jpeg';
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, type, 0.85));
    if (!blob) return file;
    return new File([blob], file.name, { type: blob.type || type });
  } finally {
    bitmap.close();
  }
}
