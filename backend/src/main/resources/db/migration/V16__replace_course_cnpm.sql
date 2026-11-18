-- "Công nghệ phần mềm" (CNPM) is not taught: replace it with
-- "Phân tích và thiết kế thuật toán" (CNTT1118, 3 credits, Khoa Công nghệ thông tin).
-- The row is renamed in place, so every post and group whose course_id pointed at CNPM
-- now points at the new course without touching those tables.
UPDATE courses
SET code = 'CNTT1118', name = 'Phân tích và thiết kế thuật toán', credits = 3
WHERE code = 'CNPM';
