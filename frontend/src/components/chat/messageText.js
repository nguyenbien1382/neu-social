/** One-line text for a message, used in the reply bar, the pinned bar and quotes. */
export function previewOf(message) {
  if (message.hiddenByAdmin) return 'Tin nhắn đã bị quản trị viên ẩn';
  if (message.recalled) return 'Tin nhắn đã bị thu hồi';
  if (message.content) return message.content;
  if (message.type === 'FILE') return message.file?.fileType === 'IMAGE' ? '[Hình ảnh]' : `[Tệp] ${message.file?.originalName ?? ''}`;
  if (message.type === 'POST') return '[Bài viết]';
  return '';
}
