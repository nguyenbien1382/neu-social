-- V3__seed_data.sql
-- Dữ liệu mẫu: phạm vi Trường Công nghệ - Đại học Kinh tế Quốc dân
-- (mã khoa, mã ngành, mã học phần là mã tạm, cần đối chiếu với mã thật của trường)

-- Các khoa thuộc Trường Công nghệ
INSERT INTO faculties (code, name) VALUES
                                       ('CNTT',  'Khoa Công nghệ thông tin'),
                                       ('HTTT',  'Khoa Hệ thống thông tin quản lý'),
                                       ('KHDL',  'Khoa Khoa học dữ liệu và Trí tuệ nhân tạo'),
                                       ('TOAN',  'Khoa Toán kinh tế');

-- Các ngành
INSERT INTO majors (faculty_id, code, name)
SELECT f.id, v.code, v.name
FROM (VALUES
          ('CNTT', 'CNTT',   'Công nghệ thông tin'),
          ('CNTT', 'KHMT',   'Khoa học máy tính'),
          ('CNTT', 'ATTT',   'An toàn thông tin'),
          ('CNTT', 'KTPM',   'Kỹ thuật phần mềm'),
          ('HTTT', 'HTTTQL', 'Hệ thống thông tin quản lý'),
          ('HTTT', 'HTTT',   'Hệ thống thông tin'),
          ('HTTT', 'KTS',    'Kinh tế số'),
          ('KHDL', 'KHDL',   'Khoa học dữ liệu'),
          ('KHDL', 'TTNT',   'Trí tuệ nhân tạo'),
          ('TOAN', 'TKT',    'Toán kinh tế'),
          ('TOAN', 'DSEB',   'Khoa học dữ liệu trong Kinh tế và Kinh doanh'),
          ('TOAN', 'ACT',    'Định phí bảo hiểm và Quản trị rủi ro (Actuary)')
     ) AS v(faculty_code, code, name)
         JOIN faculties f ON f.code = v.faculty_code;

-- Các học phần
INSERT INTO courses (faculty_id, code, name, credits)
SELECT f.id, v.code, v.name, v.credits
FROM (VALUES
          ('CNTT', 'NMLT',   'Nhập môn lập trình',                          3),
          ('CNTT', 'CTDL',   'Cấu trúc dữ liệu và giải thuật',              3),
          ('CNTT', 'LTJAVA', 'Lập trình Java',                              3),
          ('CNTT', 'LTWEB',  'Lập trình web',                               3),
          ('CNTT', 'MMT',    'Mạng máy tính',                               3),
          ('CNTT', 'HDH',    'Hệ điều hành',                                3),
          ('CNTT', 'CNPM',   'Công nghệ phần mềm',                          3),
          ('HTTT', 'CSDL',   'Cơ sở dữ liệu',                               3),
          ('HTTT', 'PTTK',   'Phân tích và thiết kế hệ thống thông tin',    3),
          ('HTTT', 'ERP',    'Hệ thống hoạch định nguồn lực doanh nghiệp',  3),
          ('HTTT', 'TMDT',   'Thương mại điện tử',                          3),
          ('KHDL', 'HM',     'Học máy',                                     3),
          ('KHDL', 'PTDL',   'Phân tích dữ liệu',                           3),
          ('KHDL', 'NMTTNT', 'Nhập môn trí tuệ nhân tạo',                   3),
          ('TOAN', 'TCC',    'Toán cao cấp',                                3),
          ('TOAN', 'TRR',    'Toán rời rạc',                                3),
          ('TOAN', 'XSTK',   'Lý thuyết xác suất và thống kê toán',         3)
     ) AS v(faculty_code, code, name, credits)
         JOIN faculties f ON f.code = v.faculty_code;

-- Thẻ chủ đề
INSERT INTO tags (name) VALUES
                            ('Tài liệu'),
                            ('Hỏi đáp'),
                            ('Ôn thi'),
                            ('Bài tập nhóm'),
                            ('Đồ án'),
                            ('Lập trình'),
                            ('Kinh nghiệm học tập'),
                            ('Thực tập'),
                            ('Việc làm'),
                            ('Học bổng'),
                            ('Sự kiện'),
                            ('Câu lạc bộ');