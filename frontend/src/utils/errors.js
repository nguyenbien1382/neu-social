export function getErrorMessage(error) {
  return error?.response?.data?.message ?? 'Có lỗi xảy ra, vui lòng thử lại';
}

export async function getBlobErrorMessage(error, fallback) {
  const data = error?.response?.data;
  if (data instanceof Blob && (!data.type || data.type.includes('json'))) {
    try {
      const parsed = JSON.parse(await data.text());
      if (parsed?.message) return parsed.message;
    } catch { /* fallback below */ }
  }
  return error?.response?.data?.message ?? fallback ?? 'Có lỗi xảy ra, vui lòng thử lại';
}
