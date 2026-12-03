"""
Generates groups_supplement.sql: 9 realistic NEU study groups populated with existing accounts,
while intentionally keeping a healthy share of active accounts with NO group membership at all.

    python generate_groups_supplement.py     # writes groups_supplement.sql next to this file

Load into PostgreSQL:
    docker cp backend/scripts/demo-data/groups_supplement.sql neu-social-db:/tmp/groups_supplement.sql
    docker exec neu-social-db psql -U neu -d neu_social -v ON_ERROR_STOP=1 -f /tmp/groups_supplement.sql
"""
import random
import sys
from datetime import datetime, timedelta
from pathlib import Path

random.seed(20261131)
sys.stdout.reconfigure(encoding="utf-8")

CUTOFF = datetime(2026, 11, 30, 16, 40, 0)

HOUR_WEIGHTS = [
    0.1, 0, 0, 0, 0, 0, 0.2, 1.0, 2.2, 3.0, 3.0, 2.3,
    1.8, 2.0, 2.6, 3.1, 2.8, 2.2, 2.1, 2.7, 3.6, 4.0, 3.2, 1.5,
]


def daytime(dt):
    if 1 <= dt.hour < 7:
        return dt.replace(hour=7, minute=0, second=0) + timedelta(minutes=random.randrange(120), seconds=random.randrange(60))
    return dt


def after_dt(lo, mean_minutes, min_gap=10, clamp=False):
    delta = min_gap + int(random.expovariate(1.0 / mean_minutes))
    dt = daytime(lo + timedelta(minutes=delta, seconds=random.randrange(60)))
    if dt <= lo:
        dt = lo + timedelta(minutes=min_gap, seconds=random.randrange(45))
    if dt > CUTOFF:
        if not clamp:
            return None
        avail = int((CUTOFF - lo).total_seconds())
        if avail <= 60:
            return CUTOFF - timedelta(seconds=random.randrange(5, 45))
        return lo + timedelta(seconds=random.randint(60, avail))
    return dt


def fmt_ts(dt):
    return f"TIMESTAMP '{dt.strftime('%Y-%m-%d %H:%M:%S')}'"


def q(s):
    if s is None:
        return "NULL"
    return "'" + str(s).replace("'", "''") + "'"


def b(v):
    return "TRUE" if v else "FALSE"


def n(v, cast="int"):
    return f"NULL::{cast}" if v is None else str(v)


def values(rows):
    return ",\n".join("    (" + ", ".join(r) + ")" for r in rows)


# ---------------------------------------------------------------------------
# Existing active accounts eligible to join groups.
# Intentionally EXCLUDED so they stay completely WITHOUT ANY GROUP (~14 active users):
#   - t1@x.com, sv5@test.com, nguyenbien138205@gmail.com (manual test accounts)
#   - tu.huaminh, phuoc.tranhuu, nhu.lamquynh, oanh.vothikim, vinh.luongthe (@demo.neu.edu.vn)
#   - 11250842, 11241965, 11223684, 11236945, 11229140, 11251639 (@st.neu.edu.vn)
# ---------------------------------------------------------------------------
ELIGIBLE_USERS = [
    # (email, major, cohort, created_iso, tier)
    ("khoa.lyminh@demo.neu.edu.vn", "KHMT", 65, "2026-09-15", "power"),
    ("duong.trinhthuy@demo.neu.edu.vn", "KHMT", 64, "2026-09-15", "normal"),
    ("vy.lethao@demo.neu.edu.vn", "HTTTQL", 65, "2026-09-15", "normal"),
    ("quan.duongminh@demo.neu.edu.vn", "HTTTQL", 66, "2026-09-16", "power"),
    ("toan.phamvan@demo.neu.edu.vn", "HTTTQL", 65, "2026-09-16", "idle"),
    ("nam.lehoang@demo.neu.edu.vn", "CNTT", 65, "2026-09-16", "power"),
    ("chau.tranminh@demo.neu.edu.vn", "KHDL", 64, "2026-09-16", "power"),
    ("han.lengoc@demo.neu.edu.vn", "TKT", 65, "2026-09-17", "normal"),
    ("ngoc.dinhbao@demo.neu.edu.vn", "KHMT", 65, "2026-09-17", "normal"),
    ("ngan.lathi@demo.neu.edu.vn", "TKT", 67, "2026-09-19", "normal"),
    ("thang.nghiemxuan@demo.neu.edu.vn", "KHDL", 66, "2026-09-19", "normal"),
    ("vinh.lequang@demo.neu.edu.vn", "KHDL", 65, "2026-09-20", "normal"),
    ("phuong.hoangmai@demo.neu.edu.vn", "CNTT", 66, "2026-09-20", "idle"),
    ("dat.kieutien@demo.neu.edu.vn", "HTTTQL", 66, "2026-09-20", "normal"),
    ("tram.thaibao@demo.neu.edu.vn", "TKT", 66, "2026-09-23", "idle"),
    ("anh.phamngoc@demo.neu.edu.vn", "CNTT", 65, "2026-09-24", "normal"),
    ("thao.luuphuong@demo.neu.edu.vn", "KHMT", 66, "2026-09-24", "normal"),
    ("manh.hoduc@demo.neu.edu.vn", "KHMT", 67, "2026-09-26", "normal"),
    ("linh.dangkhanh@demo.neu.edu.vn", "CNTT", 67, "2026-09-27", "normal"),
    ("viet.taquoc@demo.neu.edu.vn", "KHMT", 66, "2026-09-28", "idle"),
    ("hau.phungvan@demo.neu.edu.vn", "TKT", 65, "2026-09-28", "normal"),
    ("trang.hathu@demo.neu.edu.vn", "HTTTQL", 66, "2026-09-28", "normal"),
    ("duc.nguyenminh@demo.neu.edu.vn", "CNTT", 64, "2026-09-29", "normal"),
    ("huy.vuduc@demo.neu.edu.vn", "CNTT", 65, "2026-10-02", "normal"),
    ("dang.nguyenhai@demo.neu.edu.vn", "KHDL", 64, "2026-10-04", "normal"),
    ("an.tohoai@demo.neu.edu.vn", "HTTTQL", 67, "2026-10-04", "normal"),
    ("khai.buiquang@demo.neu.edu.vn", "CNTT", 66, "2026-10-05", "normal"),
    ("nhung.nguyenthihong@demo.neu.edu.vn", "HTTTQL", 64, "2026-10-08", "normal"),
    ("kiet.phantuan@demo.neu.edu.vn", "KHMT", 64, "2026-10-09", "normal"),
    ("long.caovan@demo.neu.edu.vn", "KHMT", 65, "2026-10-11", "normal"),
    ("huy.buigia@demo.neu.edu.vn", "KHDL", 66, "2026-10-11", "normal"),
    ("long.danghoang@demo.neu.edu.vn", "TKT", 66, "2026-10-13", "normal"),
    ("lan.dothi@demo.neu.edu.vn", "CNTT", 66, "2026-10-13", "normal"),
    ("linh.nguyenthuy@demo.neu.edu.vn", "TKT", 64, "2026-10-13", "normal"),
    ("tam.phamthanh@demo.neu.edu.vn", "KHDL", 65, "2026-10-15", "normal"),
    ("mai.vuongthi@demo.neu.edu.vn", "HTTTQL", 65, "2026-10-20", "normal"),
    ("ha.tranthu@demo.neu.edu.vn", "CNTT", 64, "2026-10-26", "normal"),
    ("vy.hoangkhanh@demo.neu.edu.vn", "KHDL", 66, "2026-10-31", "idle"),
    ("yen.maihai@demo.neu.edu.vn", "KHMT", 66, "2026-11-01", "normal"),
    ("uyen.daophuong@demo.neu.edu.vn", "KHDL", 67, "2026-11-06", "normal"),
    ("bao.ngogia@demo.neu.edu.vn", "CNTT", 67, "2026-11-08", "new"),
    ("anh.chungoc@demo.neu.edu.vn", "KHMT", 67, "2026-11-10", "new"),
    # Subset of November @st.neu.edu.vn users who already participate in groups
    ("11240318@st.neu.edu.vn", "KTPM", 66, "2026-11-02", "new"),
    ("11231492@st.neu.edu.vn", "ATTT", 65, "2026-11-09", "new"),
    ("11252104@st.neu.edu.vn", "TTNT", 67, "2026-11-15", "new"),
    ("11232751@st.neu.edu.vn", "CNTT", 65, "2026-11-16", "new"),
    ("11243219@st.neu.edu.vn", "HTTT", 66, "2026-11-17", "new"),
    ("11254127@st.neu.edu.vn", "KHDL", 67, "2026-11-18", "new"),
    ("11234890@st.neu.edu.vn", "KHMT", 65, "2026-11-19", "new"),
    ("11245302@st.neu.edu.vn", "TKT", 66, "2026-11-19", "new"),
    ("11255814@st.neu.edu.vn", "CNTT", 67, "2026-11-20", "new"),
    ("11246273@st.neu.edu.vn", "HTTTQL", 66, "2026-11-22", "new"),
    ("11257418@st.neu.edu.vn", "ACT", 67, "2026-11-23", "new"),
    ("11238412@st.neu.edu.vn", "ATTT", 65, "2026-11-25", "new"),
    ("11258865@st.neu.edu.vn", "TTNT", 67, "2026-11-25", "new"),
    ("11249523@st.neu.edu.vn", "KTS", 66, "2026-11-26", "new"),
    ("11239871@st.neu.edu.vn", "CNTT", 65, "2026-11-27", "new"),
    ("11240982@st.neu.edu.vn", "KHMT", 66, "2026-11-28", "new"),
]


class User:
    def __init__(self, email, major, cohort, created_iso, tier):
        self.email = email
        self.major = major
        self.cohort = cohort
        self.created_dt = datetime.fromisoformat(created_iso + "T12:00:00")
        self.tier = tier


users = [User(*row) for row in ELIGIBLE_USERS]
by_email = {u.email: u for u in users}

# ---------------------------------------------------------------------------
# 9 realistic NEU study groups (covering missing courses + campus career/exam groups)
# ---------------------------------------------------------------------------
GROUPS_SPEC = [
    {
        "name": "Lập trình Web & Spring Boot – React",
        "description": "Trao đổi bài tập lớn Lập trình web, REST API, Spring Security, React và tối ưu hiệu năng frontend/backend.",
        "course": "LTWEB",
        "major": "CNTT",
        "cohort": 65,
        "privacy": "PUBLIC",
        "approval": False,
        "owner": "nam.lehoang@demo.neu.edu.vn",
        "created": datetime(2026, 10, 8, 20, 15, 0),
        "size": 16,
        "pending": 0,
        "mods": 1,
        "affinity_majors": {"CNTT", "KTPM", "HTTTQL", "HTTT", "KTS"},
        "posts": [
            ("NORMAL", ["Tài liệu", "Lập trình"],
             "Mình ghim lại repo mẫu Spring Boot 3 + React Vite có sẵn JWT refresh token và xử lý lỗi chuẩn cho mọi người tham khảo cấu trúc thư mục khi làm BTL nhé."),
            ("QUESTION", ["Hỏi đáp", "Lập trình"],
             "Mọi người ơi lúc upload ảnh đại diện từ React qua multipart/form-data lên Spring Boot thì nên giới hạn dung lượng ở cả client lẫn application.yml đúng không ạ?"),
        ],
    },
    {
        "name": "Hội ôn thi Mạng máy tính & Hệ thống",
        "description": "Chia sẻ bài tập chia subnet, mô phỏng Cisco Packet Tracer, phân tích gói tin Wireshark và đề thi Mạng máy tính các năm.",
        "course": "MMT",
        "major": "CNTT",
        "cohort": None,
        "privacy": "PUBLIC",
        "approval": False,
        "owner": "huy.vuduc@demo.neu.edu.vn",
        "created": datetime(2026, 10, 12, 15, 40, 0),
        "size": 14,
        "pending": 0,
        "mods": 1,
        "affinity_majors": {"CNTT", "KHMT", "ATTT", "KTPM"},
        "posts": [
            ("NORMAL", ["Tài liệu", "Ôn thi"],
             "Tổng hợp file thực hành Packet Tracer cấu hình VLAN, DHCP và định tuyến tĩnh OSPF của 5 buổi lab. Ai sắp kiểm tra thực hành tải về luyện lại nha."),
            ("QUESTION", ["Hỏi đáp", "Bài tập"],
             "Trong bắt tay 3 bước TCP, nếu gói ACK cuối cùng bị mất trên đường truyền thì phía server xử lý thế nào vậy mọi người?"),
        ],
    },
    {
        "name": "Phân tích & Thiết kế Hệ thống Thông tin",
        "description": "Nhóm học tập và góp ý sơ đồ UML (Use Case, Activity, Sequence, Class Diagram) cho các lớp PTTK.",
        "course": "PTTK",
        "major": "HTTTQL",
        "cohort": 66,
        "privacy": "PRIVATE",
        "approval": True,
        "owner": "quan.duongminh@demo.neu.edu.vn",
        "created": datetime(2026, 10, 17, 21, 5, 0),
        "size": 11,
        "pending": 2,
        "mods": 1,
        "affinity_majors": {"HTTTQL", "HTTT", "KTS", "CNTT", "KTPM"},
        "posts": [
            ("NORMAL", ["Bài tập nhóm", "Hệ thống thông tin"],
             "Nhắc nhẹ các nhóm tuần này nộp bản nháp đặc tả Use Case và ERD trước thứ 6 nhé, ai cần góp ý chéo giữa các nhóm cứ đăng ảnh sơ đồ vào đây."),
            ("QUESTION", ["Hỏi đáp", "Hệ thống thông tin"],
             "Khi vẽ Sequence Diagram cho luồng xử lý báo cáo vi phạm, các bước kiểm tra quyền admin có cần vẽ rõ thành một đối tượng riêng không mọi người?"),
        ],
    },
    {
        "name": "Java Core & Lập trình hướng đối tượng",
        "description": "Hỏi đáp bài tập Lập trình Java, OOP, Collection Framework, Stream API và kinh nghiệm làm đồ án Java.",
        "course": "LTJAVA",
        "major": "KTPM",
        "cohort": 66,
        "privacy": "PUBLIC",
        "approval": False,
        "owner": "anh.phamngoc@demo.neu.edu.vn",
        "created": datetime(2026, 10, 24, 10, 25, 0),
        "size": 13,
        "pending": 0,
        "mods": 0,
        "affinity_majors": {"CNTT", "KTPM", "KHMT", "HTTT"},
        "posts": [
            ("NORMAL", ["Kinh nghiệm học tập", "Lập trình"],
             "Mấy lỗi kinh điển khi mới code Java: so sánh String bằng == thay vì .equals(), quên override hashCode khi override equals, và NullPointerException khi không kiểm tra Optional."),
            ("QUESTION", ["Hỏi đáp", "Lập trình"],
             "Mọi người cho mình hỏi khi nào nên dùng abstract class thay vì interface trong thiết kế đồ án Java ạ?"),
        ],
    },
    {
        "name": "Nhập môn Trí tuệ nhân tạo & AI NEU",
        "description": "Thảo luận thuật toán tìm kiếm, suy diễn logic, học tăng cường cơ bản và chia sẻ tài liệu môn Nhập môn TTNT.",
        "course": "NMTTNT",
        "major": "KHMT",
        "cohort": None,
        "privacy": "PUBLIC",
        "approval": True,
        "owner": "khoa.lyminh@demo.neu.edu.vn",
        "created": datetime(2026, 11, 2, 19, 30, 0),
        "size": 12,
        "pending": 1,
        "mods": 1,
        "affinity_majors": {"KHMT", "TTNT", "KHDL", "CNTT", "KTPM"},
        "posts": [
            ("NORMAL", ["Tài liệu", "Ôn thi"],
             "Mình gửi bộ mô phỏng trực quan thuật toán A* và cắt tỉa Alpha-Beta bằng Python, chạy thử từng bước trên lưới 2D dễ hiểu hơn đọc slide nhiều."),
            ("QUESTION", ["Hỏi đáp", "Ôn thi"],
             "Có bạn nào có lời giải chi tiết phần hợp giải (Resolution) trong logic vị từ của chương 4 không cho mình đối chiếu kết quả với ạ?"),
        ],
    },
    {
        "name": "Toán cao cấp & Toán rời rạc K67",
        "description": "Cộng đồng K67 cùng giải bài tập Toán cao cấp, Đại số tuyến tính, Toán rời rạc và chia sẻ đề thi các khóa trước.",
        "course": "TCC",
        "major": None,
        "cohort": 67,
        "privacy": "PUBLIC",
        "approval": False,
        "owner": "linh.dangkhanh@demo.neu.edu.vn",
        "created": datetime(2026, 11, 5, 16, 12, 0),
        "size": 15,
        "pending": 0,
        "mods": 1,
        "affinity_majors": {"CNTT", "KHMT", "KHDL", "TKT", "TTNT", "ACT", "HTTTQL"},
        "posts": [
            ("NORMAL", ["Tài liệu", "Ôn thi"],
             "Tổng hợp đề thi cuối kỳ Toán cao cấp 2 các năm 2023–2025 kèm đáp số ngắn gọn cho K67 tự bấm giờ làm thử trước kỳ thi tháng 12."),
            ("QUESTION", ["Hỏi đáp", "Bài tập"],
             "Mọi người ơi câu tính hạng của ma trận có tham số m nên biến đổi sơ cấp theo hàng hay tính định thức trước cho đỡ nhầm dấu ạ?"),
        ],
    },
    {
        "name": "Nhóm Đồ án Phân tích dữ liệu & Power BI",
        "description": "Chia sẻ dataset thực tế, công thức DAX, trực quan hóa dữ liệu bằng Python/Power BI và góp ý slide thuyết trình.",
        "course": "PTDL",
        "major": "KHDL",
        "cohort": 65,
        "privacy": "PRIVATE",
        "approval": True,
        "owner": "chau.tranminh@demo.neu.edu.vn",
        "created": datetime(2026, 11, 11, 14, 50, 0),
        "size": 9,
        "pending": 1,
        "mods": 0,
        "affinity_majors": {"KHDL", "TKT", "HTTTQL", "HTTT", "KTS", "ACT"},
        "posts": [
            ("NORMAL", ["Đồ án", "Tài liệu"],
             "Mình chia sẻ checklist dọn dữ liệu trước khi đưa vào Power BI: chuẩn hóa kiểu ngày tháng, tách bảng Dim Date riêng và xử lý giá trị âm bất thường."),
        ],
    },
    {
        "name": "Hệ điều hành – Chia sẻ bài tập & Đề thi",
        "description": "Nơi trao đổi các dạng bài tập tiến trình, đồng bộ hóa, deadlock, quản lý bộ nhớ ảo và lập lịch đĩa môn Hệ điều hành.",
        "course": "HDH",
        "major": "KHMT",
        "cohort": 66,
        "privacy": "PUBLIC",
        "approval": False,
        "owner": "ngoc.dinhbao@demo.neu.edu.vn",
        "created": datetime(2026, 11, 16, 18, 20, 0),
        "size": 10,
        "pending": 0,
        "mods": 0,
        "affinity_majors": {"KHMT", "CNTT", "KTPM", "ATTT"},
        "posts": [
            ("NORMAL", ["Ôn thi", "Thi cử"],
             "Gửi mọi người bảng so sánh nhanh 3 thuật toán thay thế trang FIFO, LRU và Optimal kèm ví dụ minh họa hiện tượng Belady rất hay hỏi trong đề trắc nghiệm."),
            ("QUESTION", ["Hỏi đáp", "Bài tập"],
             "Bài thuật toán Banker nếu tìm được nhiều hơn 1 chuỗi an toàn thì khi trình bày thi viết mình chỉ cần chỉ ra 1 chuỗi hợp lệ là đủ điểm đúng không ạ?"),
        ],
    },
    {
        "name": "Thực tập & Hướng nghiệp Công nghệ NEU",
        "description": "Chia sẻ tin tuyển dụng thực tập sinh, review phỏng vấn, sửa CV và định hướng nghề nghiệp IT/Data/ERP cho sinh viên NEU.",
        "course": None,
        "major": None,
        "cohort": None,
        "privacy": "PUBLIC",
        "approval": False,
        "owner": "duc.nguyenminh@demo.neu.edu.vn",
        "created": datetime(2026, 11, 20, 11, 10, 0),
        "size": 17,
        "pending": 0,
        "mods": 1,
        "affinity_majors": {"CNTT", "KHMT", "KHDL", "HTTTQL", "TKT", "KTPM", "ATTT", "TTNT", "HTTT", "KTS"},
        "posts": [
            ("NORMAL", ["Thực tập", "Việc làm"],
             "Tổng hợp danh sách các đợt tuyển thực tập sinh mùa xuân 2027 đang mở ở mảng Backend, Frontend và Data Analyst. Ai có thêm link tuyển dụng uy tín bổ sung dưới bình luận nhé."),
            ("QUESTION", ["Hỏi đáp", "Thực tập"],
             "Mọi người thường đưa mấy dự án cá nhân vào mục Projects trong CV 1 trang để vừa gọn mắt vừa đủ thuyết phục nhà tuyển dụng ạ?"),
        ],
    },
]

COMMENTS_POOL_NORMAL = [
    "Cảm ơn bạn đã chia sẻ, đúng tài liệu mình đang tìm!",
    "Lưu lại ngay để cuối tuần ôn, cảm ơn chủ nhóm nhiều 👍",
    "Quá hữu ích luôn, cảm ơn mọi người trong nhóm!",
    "Nhóm hoạt động chất lượng thật sự, hóng thêm bài tổng hợp tiếp theo.",
    "Mình vừa tải về xem thử, trình bày rõ ràng dễ hiểu lắm.",
]
COMMENTS_POOL_QUESTION = [
    "Đúng rồi bạn nha, làm vậy vừa chắc chắn vừa tránh lỗi phát sinh lúc demo.",
    "Theo kinh nghiệm kỳ trước của mình thì chỉ cần trình bày rõ từng bước lập luận là được điểm tối đa rồi.",
    "Chuẩn luôn bạn ạ, mình làm bài tập tuần trước cũng xử lý đúng hướng này.",
    "Bạn nên để khoảng 2–3 dự án nổi bật nhất thôi, ghi rõ vai trò và công nghệ chính là đủ ấn tượng rồi.",
    "Hôm trước thầy lớp mình cũng giải thích y hệt vậy, bạn cứ yên tâm áp dụng nhé.",
]

# ---------------------------------------------------------------------------
# Assign members, posts, comments, likes
# ---------------------------------------------------------------------------
groups = []
group_posts = []
group_comments = []
group_likes = []


class GroupObj:
    pass


class PostObj:
    pass


class CommentObj:
    pass


for gk, spec in enumerate(GROUPS_SPEC, start=1):
    g = GroupObj()
    g.k = gk
    g.spec = spec
    g.owner = by_email[spec["owner"]]
    g.created = spec["created"]

    # Pick realistic members weighted by major & cohort affinity
    cands = [u for u in users if u is not g.owner and u.created_dt < CUTOFF - timedelta(hours=4)]

    def score(u):
        s = 1.0
        if u.major in spec["affinity_majors"]:
            s *= 3.0
        if spec["cohort"] and u.cohort == spec["cohort"]:
            s *= 2.4
        if u.tier == "power":
            s *= 1.8
        elif u.tier == "idle":
            s *= 0.35
        return s

    target_n = min(len(cands), spec["size"] - 1)
    chosen = []
    pool = list(cands)
    while len(chosen) < target_n and pool:
        u = random.choices(pool, [score(x) for x in pool])[0]
        pool.remove(u)
        chosen.append(u)

    g.members = [(g.owner, "OWNER", "JOINED", g.created)]
    g.joined_map = {g.owner.email: g.created}
    for idx, u in enumerate(chosen):
        lo = max(g.created, u.created_dt)
        jdt = after_dt(lo, mean_minutes=2800, min_gap=20, clamp=True)
        role = "MODERATOR" if idx < spec["mods"] else "MEMBER"
        g.members.append((u, role, "JOINED", jdt))
        g.joined_map[u.email] = jdt

    # Pending join requests for approval-required groups
    pend_pool = [u for u in pool if u.created_dt < datetime(2026, 11, 29, 12, 0, 0)]
    for u in random.sample(pend_pool, min(len(pend_pool), spec["pending"])):
        lo = max(g.created, u.created_dt, datetime(2026, 11, 25, 8, 0, 0))
        pdt = after_dt(lo, mean_minutes=1500, min_gap=30, clamp=True)
        g.members.append((u, "MEMBER", "PENDING", pdt))

    groups.append(g)

    # Create 1-2 posts inside the group
    joined_users = [m[0] for m in g.members if m[2] == "JOINED"]
    for pi, (ptype, tags, content) in enumerate(spec["posts"]):
        author = g.owner if pi == 0 else random.choice([u for u in joined_users if u is not g.owner])
        lo = g.joined_map[author.email]
        pdt = after_dt(lo, mean_minutes=1800 if pi == 0 else 2600, min_gap=25, clamp=True)
        p = PostObj()
        p.group = g
        p.author = author
        p.ptype = ptype
        p.course = spec["course"]
        p.tags = tags
        p.content = content
        p.dt = pdt
        p.anonymous = bool(ptype == "QUESTION" and random.random() < 0.3)
        group_posts.append(p)

group_posts.sort(key=lambda p: p.dt)
for pk, p in enumerate(group_posts, start=1):
    p.k = pk
    joined_others = [m[0] for m in p.group.members if m[2] == "JOINED" and m[0] is not p.author]
    # Likes from group members
    n_likes = min(len(joined_others), random.randint(2, max(3, min(8, len(joined_others)))))
    for u in random.sample(joined_others, n_likes):
        lo = max(p.dt, p.group.joined_map[u.email])
        ldt = after_dt(lo, mean_minutes=600, min_gap=5)
        if ldt is not None:
            group_likes.append((p, u, ldt))
    # 1-2 comments from group members
    n_cmts = min(len(joined_others), random.randint(1, 2))
    cmt_pool = COMMENTS_POOL_QUESTION if p.ptype == "QUESTION" else COMMENTS_POOL_NORMAL
    chosen_txts = random.sample(cmt_pool, n_cmts)
    for u, txt in zip(random.sample(joined_others, n_cmts), chosen_txts):
        lo = max(p.dt, p.group.joined_map[u.email])
        cdt = after_dt(lo, mean_minutes=500, min_gap=10)
        if cdt is not None:
            c = CommentObj()
            c.post = p
            c.author = u
            c.content = txt
            c.dt = cdt
            group_comments.append(c)

group_comments.sort(key=lambda c: c.dt)
for ck, c in enumerate(group_comments, start=1):
    c.k = ck

# ---------------------------------------------------------------------------
# Emit SQL
# ---------------------------------------------------------------------------
group_names_sql = ", ".join(q(g.spec["name"]) for g in groups)
out = []
emit = out.append

emit(f"""-- =====================================================================
-- Supplementary study groups for NEU Social (9 active groups).
-- GENERATED by generate_groups_supplement.py — uses existing accounts and
-- leaves ~14 active accounts without any group membership.
-- =====================================================================

BEGIN;

SET LOCAL TIME ZONE 'Asia/Ho_Chi_Minh';

-- 1. Idempotent cleanup of only these 9 supplementary groups
CREATE TEMP TABLE sg_grp ON COMMIT DROP AS
    SELECT id FROM study_groups WHERE name IN ({group_names_sql});
CREATE TEMP TABLE sg_post ON COMMIT DROP AS
    SELECT id FROM posts WHERE group_id IN (SELECT id FROM sg_grp);
CREATE TEMP TABLE sg_cmt ON COMMIT DROP AS
    SELECT id FROM comments WHERE post_id IN (SELECT id FROM sg_post);

DELETE FROM notifications WHERE (target_type = 'GROUP' AND target_id IN (SELECT id FROM sg_grp))
    OR (target_type = 'POST' AND target_id IN (SELECT id FROM sg_post));
DELETE FROM comments WHERE id IN (SELECT id FROM sg_cmt);
DELETE FROM posts WHERE id IN (SELECT id FROM sg_post);
DELETE FROM study_groups WHERE id IN (SELECT id FROM sg_grp);

-- 2. Allocate sequential IDs
CREATE TEMP TABLE m (kind text, k int, id bigint, PRIMARY KEY (kind, k)) ON COMMIT DROP;
INSERT INTO m SELECT 'grp',  k, nextval(pg_get_serial_sequence('study_groups', 'id')) FROM generate_series(1, {len(groups)}) k;
INSERT INTO m SELECT 'post', k, nextval(pg_get_serial_sequence('posts', 'id'))        FROM generate_series(1, {len(group_posts)}) k;
INSERT INTO m SELECT 'cmt',  k, nextval(pg_get_serial_sequence('comments', 'id'))     FROM generate_series(1, {len(group_comments)}) k;
""")

# 3. Study groups
g_rows = []
for g in groups:
    s = g.spec
    g_rows.append([
        str(g.k), q(s["name"]), q(s["description"]),
        q(s["course"]) + ("::text" if g.k == 1 else ""),
        q(s["major"]) + ("::text" if g.k == 1 else ""),
        n(s["cohort"]), q(s["privacy"]), b(s["approval"]),
        q(g.owner.email), fmt_ts(g.created),
    ])

emit(f"""-- 3. Insert study groups
INSERT INTO study_groups (id, name, description, avatar_url, course_id, major_id, cohort, privacy, requires_approval, status, created_by, created_at)
SELECT mg.id, v.name, v.description, NULL, c.id, mj.id, v.cohort, v.privacy, v.approval, 'ACTIVE', o.id, v.ts
FROM (VALUES
{values(g_rows)}
) v(k, name, description, course, major, cohort, privacy, approval, owner_email, ts)
JOIN m mg ON mg.kind = 'grp' AND mg.k = v.k
JOIN accounts o ON o.email = v.owner_email
LEFT JOIN courses c ON c.code = v.course
LEFT JOIN majors mj ON mj.code = v.major
ORDER BY v.k;
""")

# 4. Group members
gm_rows = []
for g in groups:
    for u, role, st, ts in g.members:
        gm_rows.append([str(g.k), q(u.email), q(role), q(st), fmt_ts(ts)])

emit(f"""-- 4. Insert group members
INSERT INTO group_members (group_id, account_id, role, status, joined_at)
SELECT mg.id, a.id, v.role, v.status, v.ts
FROM (VALUES
{values(gm_rows)}
) v(gk, email, role, status, ts)
JOIN m mg ON mg.kind = 'grp' AND mg.k = v.gk
JOIN accounts a ON a.email = v.email
ON CONFLICT DO NOTHING;
""")

# 5. Posts inside the new groups
p_rows = []
for p in group_posts:
    p_rows.append([
        str(p.k), q(p.author.email),
        q(p.course) + ("::text" if p.k == 1 else ""),
        str(p.group.k), q(p.ptype), q(p.content), b(p.anonymous), fmt_ts(p.dt),
    ])

emit(f"""-- 5. Posts inside the new groups
INSERT INTO posts (id, author_id, course_id, group_id, original_post_id, post_type, content, visibility, status, is_anonymous, created_at, updated_at)
SELECT mp.id, a.id, c.id, mg.id, NULL, v.ptype, v.content, 'PUBLIC', 'VISIBLE', v.anon, v.ts, NULL
FROM (VALUES
{values(p_rows)}
) v(k, email, course, gk, ptype, content, anon, ts)
JOIN m mp ON mp.kind = 'post' AND mp.k = v.k
JOIN m mg ON mg.kind = 'grp' AND mg.k = v.gk
JOIN accounts a ON a.email = v.email
LEFT JOIN courses c ON c.code = v.course
ORDER BY v.k;
""")

tag_rows = [[str(p.k), q(t)] for p in group_posts for t in dict.fromkeys(p.tags)]
if tag_rows:
    emit(f"""INSERT INTO post_tags (post_id, tag_id)
SELECT mp.id, t.id
FROM (VALUES
{values(tag_rows)}
) v(pk, tag_name)
JOIN m mp ON mp.kind = 'post' AND mp.k = v.pk
JOIN tags t ON t.name = v.tag_name
ON CONFLICT DO NOTHING;
""")

# 6. Comments and likes
if group_comments:
    c_rows = [[str(c.k), str(c.post.k), q(c.author.email), q(c.content), fmt_ts(c.dt)] for c in group_comments]
    emit(f"""-- 6. Comments and likes on group posts
INSERT INTO comments (id, post_id, author_id, parent_id, content, status, is_anonymous, created_at, updated_at)
SELECT mc.id, mp.id, a.id, NULL, v.content, 'VISIBLE', FALSE, v.ts, NULL
FROM (VALUES
{values(c_rows)}
) v(k, pk, email, content, ts)
JOIN m mc ON mc.kind = 'cmt' AND mc.k = v.k
JOIN m mp ON mp.kind = 'post' AND mp.k = v.pk
JOIN accounts a ON a.email = v.email
ORDER BY v.k;
""")

if group_likes:
    l_rows = [[str(p.k), q(u.email), fmt_ts(ts)] for p, u, ts in group_likes]
    emit(f"""INSERT INTO post_likes (post_id, account_id, created_at)
SELECT mp.id, a.id, v.ts
FROM (VALUES
{values(l_rows)}
) v(pk, email, ts)
JOIN m mp ON mp.kind = 'post' AND mp.k = v.pk
JOIN accounts a ON a.email = v.email
ON CONFLICT DO NOTHING;
""")

emit("COMMIT;\n")

target = Path(__file__).with_name("groups_supplement.sql")
target.write_text("\n".join(out), encoding="utf-8", newline="\n")
print(f"Wrote {target}")
print(f"groups={len(groups)} memberships={len(gm_rows)} posts={len(group_posts)} comments={len(group_comments)} likes={len(group_likes)}")
