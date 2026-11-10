export function getErrorMessage(error) {
  return error?.response?.data?.message ?? 'Có lỗi xảy ra, vui lòng thử lại';
}