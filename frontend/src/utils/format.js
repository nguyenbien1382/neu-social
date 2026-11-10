export function formatSize(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`;
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
}

export const POST_VISIBILITY = { PUBLIC: 'Công khai', FRIENDS: 'Bạn bè', ONLY_ME: 'Chỉ mình tôi' };

export const PRIVACY_LABEL = { PUBLIC: 'Công khai', PRIVATE: 'Riêng tư' };
