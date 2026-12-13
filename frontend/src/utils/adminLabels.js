export const REASON_LABEL = {
  SPAM: 'Spam, quảng cáo',
  HARASSMENT: 'Quấy rối, xúc phạm',
  INAPPROPRIATE: 'Nội dung không phù hợp',
  MISINFORMATION: 'Thông tin sai sự thật',
  ACADEMIC_DISHONESTY: 'Gian lận học tập',
  OTHER: 'Lý do khác',
};

export const TARGET_LABEL = {
  POST: 'Bài viết', COMMENT: 'Bình luận', GROUP: 'Nhóm', USER: 'Tài khoản',
  MESSAGE: 'Tin nhắn', REPORT: 'Báo cáo',
  FACULTY: 'Khoa', MAJOR: 'Chuyên ngành', COURSE: 'Học phần', TAG: 'Thẻ chủ đề',
};

export const REPORT_STATUS_LABEL = { PENDING: 'Chờ xử lý', RESOLVED: 'Đã xử lý', REJECTED: 'Đã bác bỏ' };

export const STATE_LABEL = {
  VISIBLE: 'Đang hiển thị', HIDDEN: 'Đã bị ẩn', DELETED: 'Đã xóa',
  ACTIVE: 'Đang hoạt động', LOCKED: 'Đã bị khóa', INACTIVE: 'Chưa kích hoạt',
  SENT: 'Đã gửi', RECALLED: 'Đã thu hồi', MISSING: 'Không còn tồn tại',
};

export const ACTION_LABEL = {
  LOCK_ACCOUNT: 'Khóa tài khoản', UNLOCK_ACCOUNT: 'Mở khóa tài khoản', WARN_USER: 'Cảnh cáo người dùng',
  SUSPEND_ACCOUNT: 'Tạm khóa tài khoản',
  HIDE_POST: 'Ẩn bài viết', UNHIDE_POST: 'Bỏ ẩn bài viết',
  HIDE_COMMENT: 'Ẩn bình luận', UNHIDE_COMMENT: 'Bỏ ẩn bình luận',
  HIDE_MESSAGE: 'Ẩn tin nhắn', UNHIDE_MESSAGE: 'Bỏ ẩn tin nhắn',
  LOCK_GROUP: 'Khóa nhóm', UNLOCK_GROUP: 'Mở khóa nhóm',
  RESOLVE_REPORT: 'Xử lý báo cáo', REJECT_REPORT: 'Bác bỏ báo cáo',
  CREATE_CATALOG: 'Thêm danh mục', UPDATE_CATALOG: 'Sửa danh mục', DELETE_CATALOG: 'Xóa danh mục',
};

/** Where the admin can look at a reported target. Messages have no page. */
export const targetLink = (type, id) => {
  if (id == null) return null;
  if (type === 'GROUP') return `/groups/${id}`;
  if (type === 'USER') return `/users/${id}`;
  if (type === 'POST' || type === 'COMMENT') return `/posts/${id}`;
  if (type === 'COURSE') return `/courses/${id}`;
  return null;
};
