"""
Generates nov_supplement.sql: organic supplementary activity for November 2026 (2026-11-01 to 2026-11-30)
that keeps all existing September, October, and early-November data untouched.

    python generate_nov_supplement.py        # writes nov_supplement.sql next to this file

Load into PostgreSQL:
    docker exec -i neu-social-db psql -U neu -d neu_social -v ON_ERROR_STOP=1 < nov_supplement.sql

Re-runnable: deletes only the supplementary accounts created by this script and any rows created by
@demo.neu.edu.vn accounts on or after 2026-11-15, then re-inserts the November dataset cleanly.
"""
import random
import sys
from datetime import datetime, timedelta
from pathlib import Path

random.seed(20261130)
sys.stdout.reconfigure(encoding="utf-8")

# Cutoff for Nov 30 so nothing lands in the future (current local time ~16:56 on 2026-11-30)
CUTOFF = datetime(2026, 11, 30, 16, 40, 0)
PASSWORD_HASH = "$2a$10$e9nGDsBXC6hQJRXI79X.Xe9Dw1pOeeVHE8VfHX9dWgrpta.Wc5F3O"  # Demo@12345

# Vietnamese student circadian rhythm (hours 0..23)
HOUR_WEIGHTS = [
    0.15, 0.05, 0, 0, 0, 0, 0.25, 1.1, 2.2, 3.0, 3.1, 2.4,
    1.8, 1.9, 2.6, 3.1, 2.8, 2.2, 2.0, 2.6, 3.6, 4.1, 3.3, 1.6,
]


def rand_dt(day_of_nov, max_dt=CUTOFF):
    """Natural timestamp on 2026-11-<day_of_nov>, respecting CUTOFF."""
    h = random.choices(range(24), HOUR_WEIGHTS)[0]
    m = random.randrange(60)
    s = random.randrange(60)
    dt = datetime(2026, 11, day_of_nov, h, m, s)
    if dt > max_dt:
        # Scale cleanly into morning/early afternoon of Nov 30 (07:30 - 16:35)
        span_mins = int((max_dt - datetime(2026, 11, day_of_nov, 7, 30, 0)).total_seconds() // 60)
        offset = random.randrange(max(1, span_mins))
        dt = datetime(2026, 11, day_of_nov, 7, 30, 0) + timedelta(minutes=offset, seconds=random.randrange(60))
    return dt


def daytime(dt):
    """Avoid unnatural bursts between 01:00 and 06:45."""
    if 1 <= dt.hour < 7:
        return dt.replace(hour=7, minute=0, second=0) + timedelta(minutes=random.randrange(110), seconds=random.randrange(60))
    return dt


def after_dt(lo, mean_minutes, min_gap=3, clamp=False):
    """Timestamp after lo with exponential delay; None if past CUTOFF (unless clamp=True)."""
    delta = min_gap + int(random.expovariate(1.0 / mean_minutes))
    dt = daytime(lo + timedelta(minutes=delta, seconds=random.randrange(60)))
    if dt <= lo:
        dt = lo + timedelta(minutes=min_gap, seconds=random.randrange(50))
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
# Existing active @demo.neu.edu.vn users (from DB, ids 12..61, excluding LOCKED #50 & INACTIVE #60)
# Kept by email so lookups never break even if sequences shift.
# ---------------------------------------------------------------------------

EXISTING_USERS = [
    # (email, major, cohort, created_day_iso, tier)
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
    ("tu.huaminh@demo.neu.edu.vn", "TKT", 66, "2026-09-24", "normal"),
    ("anh.phamngoc@demo.neu.edu.vn", "CNTT", 65, "2026-09-24", "normal"),
    ("thao.luuphuong@demo.neu.edu.vn", "KHMT", 66, "2026-09-24", "normal"),
    ("manh.hoduc@demo.neu.edu.vn", "KHMT", 67, "2026-09-26", "normal"),
    ("linh.dangkhanh@demo.neu.edu.vn", "CNTT", 67, "2026-09-27", "normal"),
    ("viet.taquoc@demo.neu.edu.vn", "KHMT", 66, "2026-09-28", "idle"),
    ("hau.phungvan@demo.neu.edu.vn", "TKT", 65, "2026-09-28", "normal"),
    ("trang.hathu@demo.neu.edu.vn", "HTTTQL", 66, "2026-09-28", "normal"),
    ("duc.nguyenminh@demo.neu.edu.vn", "CNTT", 64, "2026-09-29", "normal"),
    ("phuoc.tranhuu@demo.neu.edu.vn", "TKT", 64, "2026-10-02", "normal"),
    ("huy.vuduc@demo.neu.edu.vn", "CNTT", 65, "2026-10-02", "normal"),
    ("dang.nguyenhai@demo.neu.edu.vn", "KHDL", 64, "2026-10-04", "normal"),
    ("an.tohoai@demo.neu.edu.vn", "HTTTQL", 67, "2026-10-04", "normal"),
    ("khai.buiquang@demo.neu.edu.vn", "CNTT", 66, "2026-10-05", "normal"),
    ("nhung.nguyenthihong@demo.neu.edu.vn", "HTTTQL", 64, "2026-10-08", "normal"),
    ("kiet.phantuan@demo.neu.edu.vn", "KHMT", 64, "2026-10-09", "normal"),
    ("anh.tranduc@demo.neu.edu.vn", "HTTTQL", 64, "2026-10-10", "normal"),
    ("long.caovan@demo.neu.edu.vn", "KHMT", 65, "2026-10-11", "normal"),
    ("huy.buigia@demo.neu.edu.vn", "KHDL", 66, "2026-10-11", "normal"),
    ("long.danghoang@demo.neu.edu.vn", "TKT", 66, "2026-10-13", "normal"),
    ("lan.dothi@demo.neu.edu.vn", "CNTT", 66, "2026-10-13", "normal"),
    ("linh.nguyenthuy@demo.neu.edu.vn", "TKT", 64, "2026-10-13", "normal"),
    ("tam.phamthanh@demo.neu.edu.vn", "KHDL", 65, "2026-10-15", "normal"),
    ("mai.vuongthi@demo.neu.edu.vn", "HTTTQL", 65, "2026-10-20", "normal"),
    ("nhu.lamquynh@demo.neu.edu.vn", "HTTTQL", 67, "2026-10-25", "normal"),
    ("ha.tranthu@demo.neu.edu.vn", "CNTT", 64, "2026-10-26", "normal"),
    ("vy.hoangkhanh@demo.neu.edu.vn", "KHDL", 66, "2026-10-31", "idle"),
    ("yen.maihai@demo.neu.edu.vn", "KHMT", 66, "2026-11-01", "normal"),
    ("oanh.vothikim@demo.neu.edu.vn", "TKT", 65, "2026-11-03", "idle"),
    ("uyen.daophuong@demo.neu.edu.vn", "KHDL", 67, "2026-11-06", "normal"),
    ("bao.ngogia@demo.neu.edu.vn", "CNTT", 67, "2026-11-08", "new"),
    ("anh.chungoc@demo.neu.edu.vn", "KHMT", 67, "2026-11-10", "new"),
    ("vinh.luongthe@demo.neu.edu.vn", "KHDL", 67, "2026-11-14", "new"),
]

# Existing active study groups in DB (id -> course_code, existing member emails)
ACTIVE_GROUPS = {
    4: ("CTDL", [
        "khoa.lyminh@demo.neu.edu.vn", "vy.lethao@demo.neu.edu.vn", "nam.lehoang@demo.neu.edu.vn",
        "chau.tranminh@demo.neu.edu.vn", "han.lengoc@demo.neu.edu.vn", "ngoc.dinhbao@demo.neu.edu.vn",
        "vinh.lequang@demo.neu.edu.vn", "anh.phamngoc@demo.neu.edu.vn", "manh.hoduc@demo.neu.edu.vn",
        "linh.dangkhanh@demo.neu.edu.vn", "huy.vuduc@demo.neu.edu.vn", "khai.buiquang@demo.neu.edu.vn",
        "huy.buigia@demo.neu.edu.vn", "lan.dothi@demo.neu.edu.vn", "tam.phamthanh@demo.neu.edu.vn",
        "ha.tranthu@demo.neu.edu.vn", "yen.maihai@demo.neu.edu.vn", "bao.ngogia@demo.neu.edu.vn",
    ]),
    5: (None, [
        "khoa.lyminh@demo.neu.edu.vn", "duong.trinhthuy@demo.neu.edu.vn", "vy.lethao@demo.neu.edu.vn",
        "quan.duongminh@demo.neu.edu.vn", "nam.lehoang@demo.neu.edu.vn", "chau.tranminh@demo.neu.edu.vn",
        "han.lengoc@demo.neu.edu.vn", "ngoc.dinhbao@demo.neu.edu.vn", "anh.phamngoc@demo.neu.edu.vn",
        "duc.nguyenminh@demo.neu.edu.vn", "dang.nguyenhai@demo.neu.edu.vn", "nhung.nguyenthihong@demo.neu.edu.vn",
        "long.caovan@demo.neu.edu.vn", "huy.buigia@demo.neu.edu.vn", "long.danghoang@demo.neu.edu.vn",
        "tam.phamthanh@demo.neu.edu.vn", "mai.vuongthi@demo.neu.edu.vn", "uyen.daophuong@demo.neu.edu.vn",
        "anh.chungoc@demo.neu.edu.vn",
    ]),
    6: ("HM", [
        "khoa.lyminh@demo.neu.edu.vn", "chau.tranminh@demo.neu.edu.vn", "han.lengoc@demo.neu.edu.vn",
        "thang.nghiemxuan@demo.neu.edu.vn", "vinh.lequang@demo.neu.edu.vn", "dang.nguyenhai@demo.neu.edu.vn",
        "an.tohoai@demo.neu.edu.vn", "long.caovan@demo.neu.edu.vn", "huy.buigia@demo.neu.edu.vn",
        "tam.phamthanh@demo.neu.edu.vn", "yen.maihai@demo.neu.edu.vn", "uyen.daophuong@demo.neu.edu.vn",
    ]),
    7: ("XSTK", [
        "quan.duongminh@demo.neu.edu.vn", "nam.lehoang@demo.neu.edu.vn", "linh.dangkhanh@demo.neu.edu.vn",
        "khai.buiquang@demo.neu.edu.vn", "kiet.phantuan@demo.neu.edu.vn", "long.danghoang@demo.neu.edu.vn",
        "lan.dothi@demo.neu.edu.vn", "linh.nguyenthuy@demo.neu.edu.vn", "mai.vuongthi@demo.neu.edu.vn",
        "ha.tranthu@demo.neu.edu.vn", "yen.maihai@demo.neu.edu.vn",
    ]),
    8: ("CNTT1118", [
        "khoa.lyminh@demo.neu.edu.vn", "nam.lehoang@demo.neu.edu.vn", "ngoc.dinhbao@demo.neu.edu.vn",
        "duc.nguyenminh@demo.neu.edu.vn", "nhung.nguyenthihong@demo.neu.edu.vn", "lan.dothi@demo.neu.edu.vn",
    ]),
    9: ("CSDL", [
        "khoa.lyminh@demo.neu.edu.vn", "quan.duongminh@demo.neu.edu.vn", "nam.lehoang@demo.neu.edu.vn",
        "han.lengoc@demo.neu.edu.vn", "vinh.lequang@demo.neu.edu.vn", "anh.phamngoc@demo.neu.edu.vn",
        "duc.nguyenminh@demo.neu.edu.vn", "an.tohoai@demo.neu.edu.vn", "long.caovan@demo.neu.edu.vn",
    ]),
}

# ---------------------------------------------------------------------------
# 24 new realistic NEU student accounts across Nov 2026
# Natural daily rhythm:
# - Early Nov fill on empty days (2, 4, 9, 12)
# - Nov 15..30 rhythm: [1, 1, 2, 1, 2, 1, 0(Sat), 1, 2, 1, 3, 1, 2, 1, 0(Sun), 1]
# ---------------------------------------------------------------------------

NEW_USERS_SPEC = [
    # (day_of_nov, full_name, student_code, major, cohort, cls_suffix, visibility, status, bio)
    (2,  "Trần Quang Minh",    "11240318", "KTPM",   66, "A", "PUBLIC",  "ACTIVE",   "Team Java & Spring Boot, thích cà phê muối"),
    (4,  "Nguyễn Khánh Huyền", "11250842", "DSEB",   67, "B", "PUBLIC",  "ACTIVE",   "K67 DSEB, đang cày Python với Toán cao cấp"),
    (9,  "Phạm Gia Khánh",     "11231492", "ATTT",   65, "A", "FRIENDS", "ACTIVE",   "CTF cuối tuần, mạng máy tính và Linux"),
    (12, "Lê Thị Minh Thư",    "11241965", "KTS",    66, "B", "PUBLIC",  "ACTIVE",   None),
    (15, "Vũ Hoàng Anh",       "11252104", "TTNT",   67, "A", "PUBLIC",  "ACTIVE",   "Mới vào K67, mong học hỏi từ các anh chị khóa trên"),
    (16, "Đỗ Mạnh Cường",      "11232751", "CNTT",   65, "B", "PUBLIC",  "ACTIVE",   "Backend intern, hay lượn thư viện tầng 5"),
    (17, "Bùi Ngọc Diệp",      "11243219", "HTTT",   66, "A", "PUBLIC",  "ACTIVE",   "SQL, Power BI và trà sữa ít đường"),
    (17, "Hoàng Trung Hiếu",   "11223684", "KTPM",   64, "A", "PUBLIC",  "ACTIVE",   "Đang làm khóa luận tốt nghiệp K64"),
    (18, "Ngô Phương Linh",    "11254127", "KHDL",   67, "B", "FRIENDS", "ACTIVE",   None),
    (19, "Đặng Văn Tùng",      "11234890", "KHMT",   65, "A", "PUBLIC",  "ACTIVE",   "Algorithms & coffee ☕"),
    (19, "Trịnh Hải Anh",      "11245302", "TKT",    66, "B", "PUBLIC",  "ACTIVE",   "Ôn XSTK mỗi tối, mục tiêu A+ kỳ này"),
    (20, "Phan Quốc Khánh",    "11255814", "CNTT",   67, "A", "PUBLIC",  "ACTIVE",   "Hay hỏi bài, cảm ơn mọi người đã rep nhiệt tình"),
    (22, "Lý Thị Thanh Mai",   "11246273", "HTTTQL", 66, "A", "PRIVATE", "ACTIVE",   None),
    (23, "Đinh Công Thành",    "11236945", "DSEB",   65, "A", "PUBLIC",  "ACTIVE",   "Data Analytics / Economics"),
    (23, "Cao Thị Kim Ngân",   "11257418", "ACT",    67, "B", "PUBLIC",  "ACTIVE",   "Yêu Toán, sợ deadline nhóm"),
    (24, "Tạ Minh Nhật",       "11247930", "KTPM",   66, "B", "PUBLIC",  "LOCKED",   None),  # spam account -> locked on Nov 24
    (25, "Mai Xuân Bách",      "11238412", "ATTT",   65, "B", "PUBLIC",  "ACTIVE",   "System & Security"),
    (25, "Hồ Thảo Nguyên",     "11258865", "TTNT",   67, "A", "PUBLIC",  "ACTIVE",   "Thích học máy và đọc paper cuối tuần"),
    (25, "Dương Tiến Dũng",    "11229140", "HTTTQL", 64, "B", "FRIENDS", "ACTIVE",   "K64 chuẩn bị thực tập cuối khóa"),
    (26, "Hà Ngọc Bích",       "11249523", "KTS",    66, "A", "PUBLIC",  "ACTIVE",   "E-commerce & UI/UX"),
    (27, "Kiều Anh Tuấn",      "11239871", "CNTT",   65, "A", "PUBLIC",  "ACTIVE",   "Fullstack JS/Java"),
    (27, "Vương Minh Khuê",    "11250496", "KHDL",   67, "A", "PUBLIC",  "INACTIVE", None),  # registered, not yet activated
    (28, "Lâm Đức Thịnh",      "11240982", "KHMT",   66, "B", "PUBLIC",  "ACTIVE",   None),
    (30, "Nguyễn Bảo Châu",    "11251639", "DSEB",   67, "A", "PUBLIC",  "ACTIVE",   "K67 vừa tạo tài khoản để tìm nhóm ôn thi cuối kỳ"),
]


class Actor:
    def __init__(self, email, major, cohort, created_dt, tier, is_new=False, status="ACTIVE", spec=None):
        self.email = email
        self.major = major
        self.cohort = cohort
        self.created_dt = created_dt
        self.tier = tier
        self.is_new = is_new
        self.status = status
        self.spec = spec


actors = []
new_actors = []
for email, major, cohort, day_iso, tier in EXISTING_USERS:
    actors.append(Actor(email, major, cohort, datetime.fromisoformat(day_iso + "T10:00:00"), tier, is_new=False))

for spec in NEW_USERS_SPEC:
    day_of_nov, full_name, code, major, cohort, suffix, vis, status, bio = spec
    email = f"{code}@st.neu.edu.vn"
    # Keep locked spammer created early morning of Nov 24 so spam post + report + lock fit naturally that day
    if code == "11247930":
        cdt = datetime(2026, 11, 24, 8, 12, 34)
    elif day_of_nov == 30:
        cdt = datetime(2026, 11, 30, 9, 24, 15)
    else:
        cdt = rand_dt(day_of_nov)
    a = Actor(email, major, cohort, cdt, "new", is_new=True, status=status, spec=spec)
    actors.append(a)
    new_actors.append(a)

by_email = {a.email: a for a in actors}
nov_spammer = by_email["11247930@st.neu.edu.vn"]

# ---------------------------------------------------------------------------
# Group joins for new active users (natural affinity to major / courses)
# ---------------------------------------------------------------------------
group_joins = []  # (group_id, actor, joined_dt)
group_members_map = {gid: set(mems) for gid, (_, mems) in ACTIVE_GROUPS.items()}

GROUP_AFFINITY = {
    4: {"CNTT", "KTPM", "KHMT", "ATTT", "TTNT"},         # CTDL
    5: {"CNTT", "KTPM", "KHMT", "ATTT", "TTNT", "HTTT"}, # CLB Lap trinh
    6: {"KHDL", "DSEB", "TTNT", "KHMT", "TKT"},          # Hoc may & PTDL
    7: {"TKT", "ACT", "KHDL", "DSEB", "KTS", "HTTTQL"},  # XSTK
    8: {"CNTT", "KTPM", "KHMT"},                         # PTTKTT (CNTT1118)
    9: {"HTTTQL", "HTTT", "CNTT", "KTPM", "KTS"},        # CSDL
}

for a in new_actors:
    if a.status != "ACTIVE" or a.created_dt >= datetime(2026, 11, 29, 20, 0, 0):
        continue
    preferred = [gid for gid, mjs in GROUP_AFFINITY.items() if a.major in mjs]
    k_join = random.choices([0, 1, 2], [25, 50, 25])[0]
    chosen = random.sample(preferred, min(len(preferred), k_join))
    for gid in chosen:
        jdt = after_dt(a.created_dt, mean_minutes=900, min_gap=15)
        if jdt is not None:
            group_joins.append((gid, a, jdt))
            group_members_map[gid].add(a.email)

# ---------------------------------------------------------------------------
# 85 unique, handcrafted-quality Vietnamese NEU campus posts for Nov 15..30
# Each entry: (category, post_type, course_code, group_id_or_None, tags, content)
# ---------------------------------------------------------------------------
POST_BANK = [
    # --- doc_share (tài liệu, đề cương, slide, note ôn thi) ---
    ("doc_share", "NORMAL", "CTDL", 4, ["Tài liệu", "Ôn thi"],
     "Mình vừa gõ lại toàn bộ phần cây AVL, cây đỏ-đen và bảng băm môn Cấu trúc dữ liệu và giải thuật thành file note gọn gàng. Ai đang ôn thi cuối kỳ cần thì cmt mình gửi link nhé."),
    ("doc_share", "NORMAL", "CSDL", 9, ["Tài liệu", "Cơ sở dữ liệu"],
     "Tổng hợp 35 câu truy vấn SQL từ cơ bản đến Window Function + bài tập chuẩn hóa 1NF–BCNF cho môn Cơ sở dữ liệu. Làm hết bộ này là yên tâm phần thực hành."),
    ("doc_share", "NORMAL", "XSTK", 7, ["Tài liệu", "Ôn thi"],
     "Bảng tóm tắt công thức ước lượng khoảng và kiểm định giả thuyết XSTK gói gọn trong 2 trang A4. Mình tự tổng hợp theo slide thầy, mọi người check giúp xem có nhầm ký hiệu nào không nhé."),
    ("doc_share", "NORMAL", "HM", 6, ["Tài liệu", "Lập trình"],
     "Chia sẻ notebook Jupyter so sánh Logistic Regression, Random Forest và XGBoost trên bộ dữ liệu tín dụng, có sẵn phần xử lý imbalanced data bằng SMOTE cho môn Học máy."),
    ("doc_share", "NORMAL", "LTWEB", None, ["Tài liệu", "Lập trình"],
     "Mình tổng hợp checklist bảo mật & tối ưu hiệu năng khi làm bài tập lớn Lập trình web (CORS, JWT refresh token, validate input, tránh N+1 query). Ai sắp bảo vệ đồ án lưu lại nhé."),
    ("doc_share", "NORMAL", "LTJAVA", None, ["Tài liệu", "Lập trình"],
     "Note lại mấy phần hay bị hỏi lúc vấn đáp đồ án Lập trình Java: sự khác nhau giữa HashMap và ConcurrentHashMap, cơ chế Garbage Collector, và vòng đời Spring Bean."),
    ("doc_share", "NORMAL", "MMT", None, ["Tài liệu", "Ôn thi"],
     "Chia sẻ bộ bài tập chia subnet VLSM và định tuyến OSPF/RIP môn Mạng máy tính có lời giải chi tiết từng bước. Hồi trước mình mất 2 buổi mới thông phần này 😅"),
    ("doc_share", "NORMAL", "HDH", None, ["Tài liệu", "Ôn thi"],
     "Tổng hợp đầy đủ ví dụ giải bài tập lập lịch CPU (FCFS, SJF, Round Robin) và thuật toán nhà băng tránh deadlock môn Hệ điều hành."),
    ("doc_share", "NORMAL", "PTTK", None, ["Tài liệu", "Hệ thống thông tin"],
     "Chia sẻ mẫu vẽ Use Case, Sequence Diagram và ERD chuẩn ký pháp cho báo cáo Phân tích và thiết kế hệ thống thông tin, kèm file draw.io để mọi người sửa lại cho nhanh."),
    ("doc_share", "NORMAL", "PTDL", 6, ["Tài liệu", "Ôn thi"],
     "Gửi mọi người bộ bài mẫu làm sạch dữ liệu & trực quan hóa bằng Pandas + Seaborn cho môn Phân tích dữ liệu, có chú thích tiếng Việt từng cell."),
    ("doc_share", "NORMAL", "TCC", None, ["Tài liệu", "Ôn thi"],
     "Tổng hợp các dạng bài tích phân suy rộng, chuỗi số và cực trị hàm nhiều biến hay ra trong đề cuối kỳ Toán cao cấp. Mình chép tay rõ ràng, ai cần bản scan cứ bảo nhé."),
    ("doc_share", "NORMAL", "TRR", None, ["Tài liệu", "Ôn thi"],
     "Note ngắn gọn thuật toán Dijkstra, Prim, Kruskal và quy hoạch động cơ bản cho môn Toán rời rạc, kèm sơ đồ chạy tay từng bước để dễ nhớ khi vào phòng thi."),
    ("doc_share", "NORMAL", "CNTT1118", 8, ["Tài liệu", "Ôn thi"],
     "Mình gom lại các bài tập chia để trị, tham lam và quy hoạch động kinh điển của môn Phân tích và thiết kế thuật toán kèm phân tích độ phức tạp O(n)."),
    ("doc_share", "NORMAL", "ERP", None, ["Tài liệu", "Hệ thống thông tin"],
     "Chia sẻ tài liệu mô tả quy trình Order-to-Cash và Procure-to-Pay trong môn ERP, có ví dụ minh họa bằng Odoo giúp viết phần phân tích nghiệp vụ dễ hơn nhiều."),
    ("doc_share", "NORMAL", "TMDT", None, ["Tài liệu", "Bài tập nhóm"],
     "Nhóm mình vừa hoàn thiện slide phân tích mô hình kinh doanh & phễu chuyển đổi cho môn Thương mại điện tử, gửi lên cho các lớp sau tham khảo cấu trúc."),
    ("doc_share", "NORMAL", "NMTTNT", None, ["Tài liệu", "Ôn thi"],
     "Tóm tắt các thuật toán tìm kiếm mù và tìm kiếm có thông tin (BFS, DFS, A*, Minimax cắt tỉa Alpha-Beta) môn Nhập môn trí tuệ nhân tạo. Phần vẽ cây Alpha-Beta rất hay ra thi!"),
    ("doc_share", "NORMAL", "NMLT", None, ["Tài liệu", "Lập trình"],
     "Bộ 60 bài luyện mảng, chuỗi, con trỏ và struct cho các bạn K67 đang học Nhập môn lập trình. Có phân mức dễ–trung bình–khó để tự luyện trước kỳ thi máy."),
    ("doc_share", "NORMAL", None, 5, ["Tài liệu", "Lập trình"],
     "CLB vừa tổng hợp lại bộ slide workshop Docker & CI/CD với GitHub Actions hôm cuối tuần. Bạn nào bận không tham gia trực tiếp được thì tải về xem lại nhé."),

    # --- exam_prep / study tips / project progress ---
    ("exam_prep", "NORMAL", "XSTK", 7, ["Kinh nghiệm học tập", "Ôn thi"],
     "Mẹo làm bài XSTK đỡ mất điểm oan: đọc kỹ đề xem phương sai tổng thể đã biết hay chưa để chọn bảng Z hay bảng t, nhiều bạn làm đúng hết mà tra nhầm bảng tiếc lắm."),
    ("exam_prep", "NORMAL", "CTDL", 4, ["Nhóm học tập", "Ôn thi"],
     "Tối thứ 4 tuần này lúc 20h30 nhóm mình mở phòng Meet cùng chữa đề cuối kỳ CTDL năm ngoái, ưu tiên phần đồ thị và cây tìm kiếm nhị phân. Ai muốn nghe ké cứ cmt nhé."),
    ("exam_prep", "NORMAL", "CSDL", 9, ["Thi cử", "Cơ sở dữ liệu"],
     "Thầy vừa báo lịch thi thực hành Cơ sở dữ liệu rơi vào tuần đầu tháng 12, thi trên PostgreSQL 60 phút và không dùng mạng. Mọi người nhớ ôn kỹ cú pháp GROUP BY với HAVING nha."),
    ("exam_prep", "NORMAL", "CNTT1118", 8, ["Bài tập nhóm", "Đồ án"],
     "Nhóm mình vừa tối ưu xong phần bài tập lớn Phân tích và thiết kế thuật toán từ O(n^2) xuống O(n log n), chạy test 100.000 phần tử mất chưa tới 0.2s, nhẹ cả người 🎉"),
    ("exam_prep", "NORMAL", "HM", 6, ["Kinh nghiệm học tập"],
     "Kinh nghiệm làm đồ án Học máy: đừng vội nhảy thẳng vào mô hình phức tạp, cứ làm EDA thật kỹ với chạy baseline đơn giản trước để có mốc so sánh khi bảo vệ."),
    ("exam_prep", "NORMAL", "LTWEB", None, ["Đồ án", "Lập trình"],
     "Sắp tới hạn nộp đồ án Lập trình web rồi, mọi người nhớ kiểm tra lại file README hướng dẫn chạy project và script tạo dữ liệu mẫu nhé, thầy rất để ý điểm này."),
    ("exam_prep", "NORMAL", "PTTK", None, ["Bài tập nhóm"],
     "Nhóm nào làm đề tài quản lý đặt lịch khám hoặc quản lý thư viện cho môn PTTK cần góp ý sơ đồ lớp không? Bọn mình vừa được cô nhận xét xong nên rút ra khá nhiều lỗi hay gặp."),
    ("exam_prep", "NORMAL", "HDH", None, ["Thi cử", "Ôn thi"],
     "Review nhanh đề thi giữa kỳ Hệ điều hành lớp sáng nay: có 1 câu tính thời gian chờ trung bình Round Robin q=4, 1 câu phân trang bộ nhớ ảo LRU, lý thuyết hỏi về thread và process."),
    ("exam_prep", "NORMAL", "MMT", None, ["Kinh nghiệm học tập"],
     "Môn Mạng máy tính ai hay nhầm 7 tầng OSI với 4 tầng TCP/IP thì cứ gắn từng giao thức cụ thể (HTTP, TCP, IP, Ethernet) vào mỗi tầng rồi tự vẽ lại 2 lần là nhớ ngay."),
    ("exam_prep", "NORMAL", "TCC", None, ["Nhóm học tập"],
     "Chiều thứ 7 có bạn nào lên thư viện tầng 5 ôn Toán cao cấp cùng không? Tự học ở phòng trọ dễ ngủ quên quá 😅"),
    ("exam_prep", "NORMAL", "PTDL", None, ["Đồ án"],
     "Vừa hoàn thành dashboard Power BI cho bài tập lớn Phân tích dữ liệu sau 3 ngày vật lộn với DAX. Cảm giác filter chạy mượt nó đã gì đâu!"),
    ("exam_prep", "NORMAL", "LTJAVA", None, ["Bài tập nhóm", "Lập trình"],
     "Team Java nhớ thống nhất format code với nhau trước khi push lên Git nha, hôm qua nhóm mình merge conflict gần 40 file chỉ vì người dùng tab người dùng 4 spaces 😭"),
    ("exam_prep", "NORMAL", "NMTTNT", None, ["Ôn thi"],
     "Mình thấy nhiều bạn bị rối phần heuristic admissible với consistent trong thuật toán A*. Nôm na là h(n) không bao giờ được ước lượng quá chi phí thực tế để đi tới đích nhé."),
    ("exam_prep", "NORMAL", "TRR", None, ["Thi cử"],
     "Lớp Toán rời rạc chiều thứ 5 có điểm chuyên cần với bài kiểm tra số 2 trên LMS rồi đó mọi người, vào kiểm tra lại xem có bị sót buổi nào không nha."),

    # --- question_course (hỏi bài theo học phần) ---
    ("question_course", "QUESTION", "CTDL", 4, ["Hỏi đáp", "Bài tập"],
     "Mọi người cho mình hỏi khi xóa một nút có đủ 2 con trong cây nhị phân tìm kiếm (BST), mình thay bằng nút lớn nhất cây con trái hay nhỏ nhất cây con phải thì đều được đúng không ạ?"),
    ("question_course", "QUESTION", "CSDL", 9, ["Hỏi đáp", "Cơ sở dữ liệu"],
     "Trong PostgreSQL, khi nào nên dùng LEFT JOIN còn khi nào dùng NOT EXISTS để tìm các học phần chưa có bài viết nào ạ? Mình viết bằng NOT IN hay bị rỗng khi có NULL."),
    ("question_course", "QUESTION", "XSTK", 7, ["Hỏi đáp", "Bài tập"],
     "Câu 4 đề cương XSTK cho cỡ mẫu n = 25, phân phối chuẩn nhưng chưa biết phương sai tổng thể thì khoảng tin cậy trung bình dùng phân phối Student bậc tự do 24 đúng không mọi người?"),
    ("question_course", "QUESTION", "HM", 6, ["Hỏi đáp", "Đồ án"],
     "Mô hình Random Forest của nhóm mình train accuracy 98% nhưng test chỉ được 74%, đã giảm max_depth xuống 8 mà vẫn bị overfit nhẹ. Mọi người thường tune thêm tham số nào ạ?"),
    ("question_course", "QUESTION", "LTWEB", None, ["Hỏi đáp", "Lập trình"],
     "Mình gọi API từ React sang Spring Boot chạy khác port thì bị lỗi CORS dù đã gắn @CrossOrigin trên controller, thêm Spring Security vào là chặn luôn. Cần cấu hình ở đâu ạ?"),
    ("question_course", "QUESTION", "LTJAVA", None, ["Hỏi đáp", "Lập trình"],
     "Mọi người cho hỏi trong Spring Data JPA khi nào nên đặt @Transactional(readOnly = true) trên service? Có thực sự giúp query nhanh hơn không ạ?"),
    ("question_course", "QUESTION", "MMT", None, ["Hỏi đáp", "Bài tập"],
     "Cho dải địa chỉ 192.168.10.0/24 cần chia thành 4 mạng con mỗi mạng tối đa 50 host thì subnet mask là /26 đúng không ạ? Mình tính ra bước nhảy 64 không biết chuẩn chưa."),
    ("question_course", "QUESTION", "HDH", None, ["Hỏi đáp", "Ôn thi"],
     "Có ai giải thích giúp mình sự khác biệt thực tế giữa Mutex và Semaphore trong Hệ điều hành không ạ? Đọc giáo trình vẫn hơi lơ mơ lúc làm câu trắc nghiệm."),
    ("question_course", "QUESTION", "CNTT1118", 8, ["Hỏi đáp", "Bài tập"],
     "Bài cái túi 0/1 (Knapsack) muốn tối ưu không gian bộ nhớ từ mảng 2 chiều xuống mảng 1 chiều thì vòng lặp trọng lượng phải duyệt ngược từ W về w[i] đúng không mọi người?"),
    ("question_course", "QUESTION", "PTTK", None, ["Hỏi đáp", "Hệ thống thông tin"],
     "Khi vẽ sơ đồ Use Case cho chức năng Đăng nhập và Quên mật khẩu, quan hệ giữa hai use case này là <<extend>> hay để tách rời ạ? Thầy lớp mình nhắc khá kỹ chỗ này."),
    ("question_course", "QUESTION", "TCC", None, ["Hỏi đáp", "Bài tập"],
     "Mọi người ơi bài tìm cực trị có điều kiện bằng nhân tử Lagrange nếu định thức Hessian bằng 0 thì kết luận thế nào ạ? Mình làm câu 7 tờ bài tập bị vướng đúng chỗ đó."),
    ("question_course", "QUESTION", "TRR", None, ["Hỏi đáp", "Ôn thi"],
     "Đồ thị có chu trình Euler với đồ thị có đường đi Euler khác nhau điều kiện bậc đỉnh thế nào vậy mọi người? Mình hay bị nhầm 2 cái này với Hamilton quá."),
    ("question_course", "QUESTION", "PTDL", None, ["Hỏi đáp", "Bài tập"],
     "Khi trực quan hóa dữ liệu doanh thu theo tháng có vài điểm outlier quá lớn làm biểu đồ bị bẹp hết phần còn lại thì nên dùng thang log hay tách riêng outlier ra chú thích ạ?"),
    ("question_course", "QUESTION", "ERP", None, ["Hỏi đáp", "Hệ thống thông tin"],
     "Có anh chị nào học môn ERP rồi cho em hỏi thi cuối kỳ thiên về phân tích tình huống doanh nghiệp hay hỏi lý thuyết từng phân hệ nhiều hơn ạ?"),
    ("question_course", "QUESTION", "TMDT", None, ["Hỏi đáp", "Thi cử"],
     "Đề thi cuối kỳ Thương mại điện tử có được mang tài liệu giấy vào phòng thi không mọi người, hay là đóng sách hoàn toàn ạ?"),
    ("question_course", "QUESTION", "NMTTNT", None, ["Hỏi đáp", "Ôn thi"],
     "Trong bài toán tô màu bản đồ bằng CSP, áp dụng kết hợp MRV với Forward Checking thì thứ tự chọn đỉnh tiếp theo ưu tiên đỉnh có ít giá trị hợp lệ nhất đúng không ạ?"),
    ("question_course", "QUESTION", "NMLT", None, ["Hỏi đáp", "Lập trình"],
     "Em học K67 mới tập code C, dùng scanf xong tới fgets nó cứ bị trôi không cho nhập chuỗi họ tên. Có cách nào xử lý gọn mà không dùng fflush(stdin) không ạ?"),
    ("question_course", "QUESTION", "CSDL", 9, ["Hỏi đáp", "Cơ sở dữ liệu"],
     "Nếu bảng posts có khoảng 500 nghìn dòng và hay lọc theo (status, created_at DESC) thì tạo composite index đúng thứ tự đó sẽ hiệu quả hơn 2 index rời đúng không mọi người?"),
    ("question_course", "QUESTION", "CTDL", 4, ["Hỏi đáp", "Thi cử"],
     "Mọi người cho mình hỏi nhanh: độ phức tạp trung bình và xấu nhất của QuickSort khác nhau thế nào, và cách chọn pivot kiểu nào để hạn chế rơi vào O(n^2) ạ?"),
    ("question_course", "QUESTION", "XSTK", 7, ["Hỏi đáp", "Ôn thi"],
     "Cho mình hỏi câu xác suất có điều kiện: đề cho 3 lô hàng có tỷ lệ phế phẩm khác nhau, lấy ngẫu nhiên 1 sản phẩm thấy là phế phẩm thì tính xác suất nó thuộc lô 2 là dùng công thức Bayes đúng không ạ?"),

    # --- coding_help (hỏi đáp kỹ thuật & công cụ) ---
    ("coding_help", "QUESTION", None, 5, ["Hỏi đáp", "Lập trình"],
     "Mọi người ơi, chạy docker compose up trên Windows bị báo cổng 5432 đã bị chiếm dù mình tắt Postgres local rồi, kiểm tra process nào đang giữ port bằng lệnh gì trên PowerShell ạ?"),
    ("coding_help", "QUESTION", None, 5, ["Hỏi đáp", "Lập trình"],
     "Trong React dùng TanStack Query thì sau khi gửi form tạo bài viết thành công nên gọi invalidateQueries hay update thẳng vào cache bằng setQueryData ạ?"),
    ("coding_help", "QUESTION", None, None, ["Hỏi đáp", "Lập trình"],
     "Mình lỡ commit file .env chứa mật khẩu test lên nhánh dev (chưa push lên GitHub), giờ muốn gỡ file đó khỏi commit gần nhất mà vẫn giữ nguyên code đã sửa thì dùng lệnh git nào ạ?"),
    ("coding_help", "QUESTION", None, 5, ["Hỏi đáp", "Lập trình"],
     "Các anh chị đi làm rồi cho em hỏi mới học backend Java thì nên tập trung làm chắc Spring Boot + PostgreSQL hay học thêm microservice sớm ạ?"),
    ("coding_help", "QUESTION", None, None, ["Hỏi đáp", "Lập trình"],
     "Có ai dùng VS Code chạy dự án Python mà terminal tự động kích hoạt nhầm venv cũ không ạ? Mình đổi interpreter rồi mà mở tab terminal mới vẫn ăn môi trường cũ."),
    ("coding_help", "QUESTION", None, None, ["Hỏi đáp", "Lập trình"],
     "Khi thiết kế REST API phân trang danh sách bài viết dài, mọi người hay dùng offset/limit hay cursor pagination hơn ạ?"),
    ("coding_help", "QUESTION", None, 5, ["Hỏi đáp", "Lập trình"],
     "Mình build frontend Vite báo lỗi Out of Memory trên máy RAM 8GB, tăng NODE_OPTIONS=--max-old-space-size=4096 có ổn không mọi người?"),
    ("coding_help", "QUESTION", None, None, ["Hỏi đáp", "Cơ sở dữ liệu"],
     "Flyway báo checksum mismatch sau khi mình lỡ sửa 1 dòng comment trong file V5__posts.sql cũ. Cách xử lý chuẩn mà không phải drop database là gì ạ?"),

    # --- career_intern (thực tập, việc làm, học bổng, sự kiện) ---
    ("career_intern", "NORMAL", None, None, ["Thực tập", "Việc làm"],
     "Công ty công nghệ chỗ anh mình làm đang mở đợt tuyển Thực tập sinh QA/Tester và Frontend React cho sinh viên năm 3–4, làm part-time 3 buổi/tuần có hỗ trợ lương. Ai cần JD nhắn mình gửi nhé."),
    ("career_intern", "NORMAL", None, None, ["Học bổng", "Sự kiện"],
     "Thông báo học bổng tài năng công nghệ kỳ 1 năm học 2026–2027 sắp hết hạn nộp hồ sơ vào đầu tuần sau. Bạn nào GPA >= 3.4 và có hoạt động nghiên cứu khoa học nhớ nộp sớm kẻo nghẽn cổng."),
    ("career_intern", "NORMAL", None, None, ["Sự kiện", "Câu lạc bộ"],
     "Chiều thứ 6 tuần này hội trường A2 có buổi talkshow chia sẻ kinh nghiệm phỏng vấn Data Engineer & AI Engineer từ các anh chị cựu sinh viên K61–K62. Vào cửa tự do nhé mọi người!"),
    ("career_intern", "NORMAL", None, None, ["Thực tập", "Kinh nghiệm học tập"],
     "Vừa hoàn thành vòng phỏng vấn kỹ thuật thực tập Data Analyst. Chia sẻ nhẹ: họ hỏi SQL cực kỹ (JOIN, CTE, tính retention theo tháng) và 1 tình huống đọc biểu đồ doanh thu giảm bất thường."),
    ("career_intern", "NORMAL", None, 5, ["Sự kiện", "Lập trình"],
     "CLB Lập trình NEU tổ chức buổi mock interview giải thuật 1-1 vào sáng Chủ nhật tới cho các bạn chuẩn bị apply kỳ thực tập mùa xuân. Link đăng ký slot ở phần giới thiệu nhóm nha."),
    ("career_intern", "NORMAL", None, None, ["Việc làm", "Thực tập"],
     "Mẹo nhỏ khi viết CV sinh viên IT chưa có nhiều kinh nghiệm đi làm: ghi rõ 2–3 đồ án môn học tâm đắc nhất, nêu cụ thể công nghệ dùng, vai trò của bạn và số liệu/tính năng hoàn thiện được."),
    ("career_intern", "NORMAL", None, None, ["Học bổng"],
     "Mình vừa nhận được mail đậu học bổng khuyến khích học tập loại Giỏi 🎉 Cảm ơn mấy bạn trong nhóm học tập kỳ trước đã kéo nhau ôn thi thâu đêm!"),
    ("career_intern", "QUESTION", None, None, ["Hỏi đáp", "Thực tập"],
     "Các anh chị K64 cho em hỏi nộp báo cáo thực tập tốt nghiệp có bắt buộc phải có dấu đỏ của công ty ngay lúc nộp bản mềm không hay lúc nộp bản cứng mới cần ạ?"),
    ("career_intern", "QUESTION", None, None, ["Hỏi đáp", "Việc làm"],
     "Đi phỏng vấn vị trí Java Backend Intern thường có bị hỏi live-coding thuật toán khó cỡ LeetCode Hard không mọi người, hay chủ yếu là Easy/Medium + OOP + SQL ạ?"),

    # --- campus_life (đời sống sinh viên NEU, lịch học, thư viện, hỏi chung) ---
    ("campus_life", "NORMAL", None, None, ["Thi cử"],
     "Sáng nay lên thư viện tầng 5 lúc 8h15 mà gần kín bàn rồi, đúng không khí mùa thi cuối kỳ NEU. Ai đi nhớ mang thêm áo khoác nhé, điều hòa hôm nay khá lạnh."),
    ("campus_life", "NORMAL", None, None, ["Sự kiện"],
     "Tuần sau cổng đăng ký tín chỉ học kỳ 2 bắt đầu mở theo từng khóa, mọi người nhớ check trước lịch tiên quyết các môn chuyên ngành để khỏi bị trùng ca nha."),
    ("campus_life", "NORMAL", None, None, ["Kinh nghiệm học tập"],
     "Đổi từ học dồn 4 tiếng liên tục sang Pomodoro 45 phút học – 10 phút nghỉ thấy đỡ oải hẳn, nhất là lúc cày mấy môn lý thuyết dài như Hệ điều hành với Mạng máy tính."),
    ("campus_life", "NORMAL", None, None, ["Bài tập nhóm"],
     "Cuối cùng cũng bảo vệ xong bài tập lớn cuối cùng của kỳ này! Giờ chỉ còn tập trung ôn thi viết nữa thôi, cố lên mọi người ơi 💪"),
    ("campus_life", "NORMAL", None, None, [],
     "Trời Hà Nội cuối tháng 11 se lạnh đi học ca 1 ở nhà A2 thật sự cần một ý chí sắt đá ☕"),
    ("campus_life", "NORMAL", None, None, ["Câu lạc bộ"],
     "Cảm ơn các bạn K67 đã tham gia buổi chia sẻ kinh nghiệm chọn chuyên ngành tối qua đông vui quá trời. Có câu hỏi nào chưa kịp giải đáp cứ đăng lên đây nhé."),
    ("campus_life", "QUESTION", None, None, ["Hỏi đáp"],
     "Mọi người ơi phòng tự học tầng 4 thư viện hôm nay có mở cửa đến tối không ạ, hay chỉ tầng 5 mới mở muộn mùa thi?"),
    ("campus_life", "QUESTION", None, None, ["Hỏi đáp", "Thi cử"],
     "Nếu bị trùng lịch thi 2 môn học cải thiện trong cùng một ca thì mình làm đơn xin hoãn/đổi ca ở phòng Quản lý đào tạo trước bao nhiêu ngày ạ?"),
    ("campus_life", "QUESTION", None, None, ["Hỏi đáp"],
     "Quanh khu Trần Đại Nghĩa – Giải Phóng có quán cà phê nào yên tĩnh, ổ cắm nhiều để ngồi họp nhóm làm đồ án khoảng 4–5 người không mọi người?"),
    ("campus_life", "QUESTION", None, None, ["Hỏi đáp", "Kinh nghiệm học tập"],
     "Kỳ sau mình định học song song Cấu trúc dữ liệu với Cơ sở dữ liệu và Xác suất thống kê, tổng 19 tín chỉ thì có bị nặng quá không ạ?"),
    ("campus_life", "NORMAL", None, None, ["Kinh nghiệm học tập"],
     "Mình nhận ra cách ôn thi hiệu quả nhất là thử giảng lại bài cho bạn cùng nhóm nghe. Chỗ nào mình nói bị khựng là đúng chỗ chưa hiểu bản chất luôn."),
    ("campus_life", "NORMAL", None, 5, ["Lập trình", "Sự kiện"],
     "Cuối tháng rồi, khoe nhẹ thành quả tháng 11 của mọi người đi nào: xong mấy đồ án rồi, còn nợ mấy deadline? 😄"),
    ("campus_life", "QUESTION", None, None, ["Hỏi đáp"],
     "Mọi người cho hỏi thẻ sinh viên bị mờ mã vạch có cần làm lại trước khi vào phòng thi cuối kỳ không hay mang kèm CCCD là được ạ?"),
    ("campus_life", "NORMAL", None, None, ["Tài liệu", "Kinh nghiệm học tập"],
     "Ai hay lưu tài liệu rải rác trên Zalo rồi lúc cần tìm không thấy thì nên gom hết vào một thư mục Google Drive chia theo từng học kỳ từ sớm, tới mùa thi nhàn hơn bao nhiêu."),
    ("campus_life", "NORMAL", None, None, ["Thi cử"],
     "Chúc mọi người tuần cuối tháng 11 chạy nước rút đồ án thật suôn sẻ và giữ sức khỏe để bước vào đợt thi cuối kỳ nha!"),
    ("campus_life", "QUESTION", None, None, ["Hỏi đáp"],
     "K67 muốn tham gia nghiên cứu khoa học sinh viên từ năm nhất thì cần tìm giảng viên hướng dẫn từ kỳ mấy là hợp lý nhất ạ?"),
]

assert len(POST_BANK) == 85, f"Expected 85 posts, got {len(POST_BANK)}"

# Daily post targets across Nov 15..30 (sum = 85; natural weekday peaks & weekend troughs)
DAILY_POST_COUNTS = {
    15: 3,  # Sun
    16: 6,  # Mon
    17: 5,  # Tue
    18: 7,  # Wed
    19: 6,  # Thu
    20: 5,  # Fri
    21: 3,  # Sat
    22: 4,  # Sun
    23: 8,  # Mon
    24: 6,  # Tue
    25: 9,  # Wed
    26: 7,  # Thu
    27: 5,  # Fri
    28: 3,  # Sat
    29: 4,  # Sun
    30: 4,  # Mon (up to 16:40)
}
assert sum(DAILY_POST_COUNTS.values()) == len(POST_BANK)

# Contextual comments per category (so comments actually match the post!)
COMMENTS_BY_CAT = {
    "doc_share": [
        "Cảm ơn bạn nhiều nha, đúng lúc đang cần ôn phần này!",
        "Tài liệu trình bày sạch sẽ dễ đọc quá, đã lưu lại ôn dần 👍",
        "Bạn ơi cho mình xin bản PDF với ạ, cảm ơn bạn trước!",
        "Đúng cứu tinh mùa thi cuối kỳ rồi 🙏",
        "Mình vừa đọc lướt qua thấy khá đầy đủ, cảm ơn bạn đã chia sẻ.",
        "Lưu gấp về tối nay đọc, cảm ơn chủ thớt nhiều!",
        "Mình bổ sung thêm là đề năm ngoái có hỏi khá kỹ phần cuối chương nữa nhé.",
        "Xin phép chia sẻ lại cho mấy bạn trong nhóm học tập lớp mình nha.",
        "Tài liệu chất lượng thật sự, cảm ơn bạn!",
        "Đọc note của bạn dễ hiểu hơn đọc slide gốc bao nhiêu 😅",
    ],
    "exam_prep": [
        "Chuẩn luôn, kỳ trước mình cũng suýt mất điểm chỗ này.",
        "Cho mình đăng ký một slot tối nay nghe ké với nhé!",
        "Cảm ơn bạn đã nhắc, may quá vừa check lại thì đúng là thiếu thật.",
        "Cố lên nha, xong đợt này là thở phào rồi 💪",
        "Thứ 7 mình cũng định lên tầng 5 thư viện, hẹn nhau đi chung cho có động lực!",
        "Chúc mừng nhóm bạn nha 🎉 tối ưu xuống dưới 1 giây là quá xịn rồi.",
        "Kinh nghiệm hữu ích quá, để nhóm mình rà lại trước khi nộp.",
        "Cảm ơn review nóng hổi của bạn, sáng mai tới lượt lớp mình thi rồi 😭",
        "Mình xác nhận nhé, thầy chấm khá kỹ phần giải thích cách chạy.",
    ],
    "question_course": [
        "Đúng rồi bạn ạ, thay bằng nút lớn nhất bên trái hoặc nhỏ nhất bên phải đều giữ nguyên tính chất BST nhé.",
        "Nên dùng LEFT JOIN ... WHERE ... IS NULL hoặc NOT EXISTS bạn nha, NOT IN rất dễ dính bẫy khi có giá trị NULL.",
        "Chuẩn luôn, chưa biết phương sai tổng thể và n < 30 thì tra bảng Student bậc n - 1 là đúng rồi.",
        "Bạn thử tăng min_samples_leaf lên 5–10 và dùng cross-validation k=5 xem độ chênh train/test có giảm không.",
        "Với Spring Security bạn cần khai báo bean CorsConfigurationSource và bật .cors(Customizer.withDefaults()) trong SecurityFilterChain nhé.",
        "Đặt readOnly = true giúp Hibernate bỏ qua dirty checking nên nhẹ bộ nhớ và đỡ tốn CPU hơn khi chỉ đọc dữ liệu.",
        "Chuẩn rồi bạn, /26 cho 4 mạng con mỗi mạng 62 host khả dụng, vừa đẹp cho yêu cầu 50 host.",
        "Hiểu nôm na là Mutex chỉ cho 1 luồng giữ khóa và chính luồng đó mở, còn Semaphore là bộ đếm cho phép tối đa N luồng vào cùng lúc.",
        "Đúng rồi, duyệt ngược từ W về w[i] để mỗi vật chỉ được chọn tối đa một lần, duyệt xuôi sẽ thành bài toán không giới hạn số lượng.",
        "Nên để tách rời hoặc chỉ extend khi luồng đó là nhánh tùy chọn phát sinh trực tiếp từ bước đăng nhập nhé.",
        "Nếu định thức bằng 0 thì chưa đủ điều kiện kết luận bằng tiêu chuẩn cấp 2, phải xét trực tiếp sự biến thiên của hàm quanh điểm dừng bạn ạ.",
        "Chu trình Euler yêu cầu mọi đỉnh đều có bậc chẵn, còn đường đi Euler cho phép có đúng 2 đỉnh bậc lẻ nhé.",
        "Bạn dùng biểu đồ bình thường nhưng cắt chú thích riêng điểm outlier hoặc vẽ thêm một chart phụ sẽ dễ đọc với người xem hơn thang log.",
        "Đề hay có 1 câu phân tích quy trình nghiệp vụ thực tế chiếm nhiều điểm, bạn nhớ nắm rõ luồng dữ liệu giữa các phòng ban nhé.",
        "Kỳ trước lớp mình thi đề đóng hoàn toàn 60 phút, có cả trắc nghiệm và 2 câu tự luận ngắn.",
        "Đúng rồi bạn, MRV chọn biến còn ít miền giá trị nhất trước để phát hiện nhánh cụt càng sớm càng tốt.",
        "Bạn thêm một dấu cách trước %c hoặc dùng getchar() dọn ký tự xuống dòng còn sót trong bộ đệm trước khi gọi fgets là ổn ngay.",
        "Composite index (status, created_at DESC) ăn khớp cả điều kiện lọc lẫn sắp xếp nên tối ưu hơn nhiều so với 2 index rời nhé.",
        "Trung bình là O(n log n), xấu nhất O(n^2) khi mảng đã sắp xếp mà chọn pivot đầu/cuối; chọn median-of-three hoặc random pivot sẽ tránh được.",
        "Chính xác là dùng Bayes kết hợp công thức xác suất đầy đủ ở mẫu số đó bạn!",
    ],
    "coding_help": [
        "Trên PowerShell bạn chạy `netstat -ano | findstr :5432` để xem PID nào đang chiếm cổng nhé, thường là service PostgreSQL chạy ngầm.",
        "Đa số trường hợp cứ gọi invalidateQueries là an toàn và đồng bộ nhất, chỉ dùng setQueryData khi cần optimistic UI thật mượt.",
        "Bạn dùng `git reset --soft HEAD~1`, rồi `git reset HEAD .env` và thêm `.env` vào `.gitignore` trước khi commit lại nhé.",
        "Cứ nắm thật chắc Java Core, Spring Boot, SQL và thiết kế API sạch trước đã em ạ, làm vững nền tảng rồi học microservice sau sẽ nhanh hơn nhiều.",
        "Bạn mở Settings của VS Code tắt thử mục Python Terminal Activate Environment hoặc đóng hẳn cửa sổ VS Code mở lại xem sao.",
        "Offset/limit dễ làm cho bảng quản trị có số trang, còn feed bài viết cuộn vô hạn thì cursor pagination mượt và không bị nhảy dòng khi có bài mới.",
        "Tăng max-old-space-size lên 4096 là hết lỗi ngay đó bạn, máy mình 8GB chạy build cũng hay phải set biến đó.",
        "Chạy `flyway repair` hoặc khôi phục lại đúng file migration cũ giống như bản đã chạy trong bảng `flyway_schema_history` nhé.",
    ],
    "career_intern": [
        "Bạn ơi cho mình xin JD vị trí Frontend với ạ, cảm ơn bạn nhiều!",
        "Cảm ơn bạn đã chia sẻ kinh nghiệm phỏng vấn chi tiết quá 👍",
        "Chúc mừng bạn nhận học bổng nha 🎉 xứng đáng quá!",
        "Đã đăng ký một suất chiều thứ 6, hy vọng nghe được nhiều chia sẻ thực tế từ các anh chị.",
        "Lúc nộp bản mềm trên cổng chỉ cần bản PDF có xác nhận của giảng viên hướng dẫn, khi nộp bản cứng mới cần dấu đỏ của đơn vị thực tập nha em.",
        "Intern thường chỉ hỏi Easy đến Medium thôi em, chủ yếu kiểm tra tư duy phân tích, OOP, cấu trúc dữ liệu cơ bản và vài câu SQL JOIN/GROUP BY.",
        "Mẹo viết CV thực tế quá, trước mình toàn liệt kê tên công nghệ mà quên mô tả mình đã làm phần nào trong đồ án.",
        "Cảm ơn thông tin của bạn, mình nhắn tin xin link nộp hồ sơ nhé!",
    ],
    "campus_life": [
        "Công nhận tầng 5 mùa này cứ phải đi trước 8h mới có chỗ gần ổ điện 😅",
        "Cảm ơn bạn nhắc lịch đăng ký tín chỉ, tí nữa thì quên mất!",
        "Mình cũng đang thử Pomodoro 45/10, thấy tập trung hơn hẳn lúc cày đề cương.",
        "Chúc mừng thoát kiếp deadline nhé 🎉 giờ sang chế độ ôn thi thôi!",
        "Sáng nay ra khỏi nhà gió lạnh thật sự, chỉ muốn nằm ngủ tiếp 😂",
        "Tầng 4 đóng lúc 17h30 nhé bạn, chỉ có tầng 5 mở đến 21h trong đợt ôn thi thôi.",
        "Bạn nộp đơn ở phòng Quản lý đào tạo trước ngày thi ít nhất 5 ngày làm việc kèm minh chứng lịch thi trùng nhé.",
        "Dọc ngõ Tự Do với Trần Đại Nghĩa có mấy quán tầng 2 khá yên tĩnh, nhiều ổ cắm cho nhóm ngồi làm bài đó bạn.",
        "19 tín mà dính cả 3 môn đó thì hơi căng đợt cuối kỳ đấy, nếu không vội ra trường thì tách bớt 1 môn sang kỳ sau cho nhẹ đầu.",
        "Mang kèm CCCD bản gốc là được vào phòng thi nhé bạn, nhưng rảnh thì vẫn nên làm lại thẻ để dùng cho tiện.",
        "Từ cuối kỳ 2 năm nhất bắt đầu đọc tài liệu rồi liên hệ thầy cô đầu năm 2 là đẹp nhất em ạ.",
        "Mình vẫn còn 1 báo cáo môn PTTK thứ 6 này nộp, nhìn mọi người xong hết mà ham quá 😭",
    ],
}

REPLIES_POOL = [
    "Cảm ơn bạn nhiều nha, mình làm được rồi!",
    "Ok để mình thử lại theo cách bạn hướng dẫn nhé 👍",
    "Chuẩn luôn, mình vừa check lại đúng là như vậy thật.",
    "Haha cảm ơn bạn, may quá hỏi sớm không thì toang.",
    "Mình gửi qua tin nhắn rồi nhé, bạn check thử xem mở được chưa.",
    "Cảm ơn anh/chị đã giải đáp chi tiết ạ 🙏",
    "Ý kiến hợp lý đó, để nhóm mình áp dụng luôn.",
    "Cảm ơn bạn nha, hẹn gặp trên thư viện!",
    "À ra thế, giờ mình mới hiểu rõ chỗ này!",
    "Nhận được rồi ạ, cảm ơn bạn nhiều!",
]

SHARE_TEXTS = [
    "Lưu lại để ôn thi cuối kỳ",
    "Đúng phần môn này mình đang tìm 👍",
    "Chia sẻ cho mấy bạn cùng lớp tham khảo",
    "Note này tổng hợp kỹ thật, cảm ơn chủ bài viết",
    "Tag nhẹ mấy đứa cùng nhóm vào đọc nha",
    None,
]

# ---------------------------------------------------------------------------
# Build posts across Nov 15..30 (mixing existing active users ~65% & new users ~35%)
# ---------------------------------------------------------------------------
WEIGHT = {"power": 4.2, "normal": 1.6, "idle": 0.25, "new": 1.5}


class Post:
    pass


posts = []
shuffled_bank = list(POST_BANK)
random.shuffle(shuffled_bank)
bank_idx = 0

for day_of_nov, count in DAILY_POST_COUNTS.items():
    for _ in range(count):
        cat, ptype, course, gid, tags, content = shuffled_bank[bank_idx]
        bank_idx += 1
        dt = rand_dt(day_of_nov)

        # Pick an eligible author (created before dt, ACTIVE, and member of group if gid is set)
        eligible = [
            a for a in actors
            if a.status == "ACTIVE"
            and a.created_dt + timedelta(minutes=25) < dt
            and (gid is None or a.email in group_members_map[gid])
        ]
        # Prefer major-aligned authors for course posts
        weights = []
        for a in eligible:
            wt = WEIGHT[a.tier]
            if a.is_new:
                wt *= 1.35
            if gid is not None and a.major in GROUP_AFFINITY.get(gid, set()):
                wt *= 1.8
            weights.append(wt)
        author = random.choices(eligible, weights)[0]

        p = Post()
        p.author = author
        p.cat = cat
        p.ptype = ptype
        p.course = course
        p.gid = gid
        p.tags = list(tags)
        p.content = content
        p.dt = dt
        p.anonymous = bool(gid is not None and ptype == "QUESTION" and random.random() < 0.25)
        p.visibility = "PUBLIC" if gid is not None else random.choices(["PUBLIC", "FRIENDS", "ONLY_ME"], [84, 13, 3])[0]
        p.status = "VISIBLE"
        p.original = None
        p.special = None
        posts.append(p)

# 6 realistic moderation-related posts scattered on specific days (Nov 16, 18, 19, 24, 28, 30)
def add_special_post(author, dt, ptype, content, tags, special, status="VISIBLE"):
    p = Post()
    p.author = author
    p.cat = "special"
    p.ptype = ptype
    p.course = None
    p.gid = None
    p.tags = tags
    p.content = content
    p.dt = dt
    p.anonymous = False
    p.visibility = "PUBLIC"
    p.status = status
    p.original = None
    p.special = special
    posts.append(p)
    return p


sp_nov16 = add_special_post(
    by_email["dat.kieutien@demo.neu.edu.vn"],
    datetime(2026, 11, 16, 14, 22, 10),
    "NORMAL",
    "Nhận tăng follow TikTok, Facebook giá sinh viên chỉ từ 30k, bảo hành trọn đời, inbox ngay!",
    [], "spam_nov16", status="HIDDEN"
)
sp_nov18 = add_special_post(
    by_email["thao.luuphuong@demo.neu.edu.vn"],
    datetime(2026, 11, 18, 19, 41, 18),
    "NORMAL",
    "Nhận chạy hộ bài tập lớn môn Lập trình web, Cơ sở dữ liệu và viết báo cáo thực tập trọn gói, cam kết qua môn.",
    ["Bài tập"], "cheat_nov18", status="HIDDEN"
)
sp_nov19 = add_special_post(
    by_email["manh.hoduc@demo.neu.edu.vn"],
    datetime(2026, 11, 19, 10, 15, 42),
    "QUESTION",
    "Mọi người ơi nghe đồn kỳ này lịch thi cuối kỳ bị lùi thêm 1 tuần có đúng không ạ? Mình chưa thấy thông báo trên cổng đào tạo.",
    ["Hỏi đáp", "Thi cử"], "misinfo_nov19", status="VISIBLE"
)
sp_nov24 = add_special_post(
    nov_spammer,
    datetime(2026, 11, 24, 9, 5, 11),
    "NORMAL",
    "Tuyển cộng tác viên đánh máy tại nhà lương 400k/ngày, không cọc, nhắn tin mình gửi link nhóm Telegram liền tay!",
    [], "spam_nov24", status="HIDDEN"
)
sp_nov28 = add_special_post(
    by_email["viet.taquoc@demo.neu.edu.vn"],
    datetime(2026, 11, 28, 16, 8, 55),
    "NORMAL",
    "Pass gấp tài khoản Netflix, Spotify, ChatGPT giá siêu rẻ dùng chung chỉ 25k/tháng, ai mua ib nhé.",
    [], "spam_nov28", status="VISIBLE"
)
sp_nov30 = add_special_post(
    by_email["long.danghoang@demo.neu.edu.vn"],
    datetime(2026, 11, 30, 10, 48, 22),
    "NORMAL",
    "Có bộ đáp án đề thi trắc nghiệm XSTK sát đề thật, bạn nào cần mua ôn gấp nhắn riêng mình nha.",
    ["Ôn thi"], "cheat_nov30", status="VISIBLE"
)

# 6 natural share posts of earlier public posts in Nov 15..29
shareable = [p for p in posts if p.gid is None and p.visibility == "PUBLIC" and p.special is None and p.dt < datetime(2026, 11, 28, 20, 0, 0)]
share_posts = []
for orig in random.sample(shareable, 6):
    cands = [a for a in actors if a.status == "ACTIVE" and a is not orig.author and a.created_dt < orig.dt]
    sharer = random.choices(cands, [WEIGHT[a.tier] for a in cands])[0]
    sdt = after_dt(orig.dt, mean_minutes=1400, min_gap=45)
    if sdt is None:
        continue
    sp = Post()
    sp.author = sharer
    sp.cat = "share"
    sp.ptype = "SHARE"
    sp.course = None
    sp.gid = None
    sp.tags = []
    sp.content = random.choice(SHARE_TEXTS)
    sp.dt = sdt
    sp.anonymous = False
    sp.visibility = random.choices(["PUBLIC", "FRIENDS"], [85, 15])[0]
    sp.status = "VISIBLE"
    sp.original = orig
    sp.special = None
    share_posts.append(sp)
posts.extend(share_posts)

posts.sort(key=lambda p: p.dt)
for k, p in enumerate(posts, start=1):
    p.k = k

# ---------------------------------------------------------------------------
# Comments, replies, likes, saved posts
# ---------------------------------------------------------------------------
class Comment:
    pass


comments = []
likes = []    # (post, actor, dt)
saved = []    # (actor, post, dt)
accepted_answers = []  # (post, comment)

# Keep track of specific comments for Nov 21, 26, 29 reports
toxic_cmt_nov21 = None
normal_cmt_nov26 = None
toxic_cmt_nov29 = None

for p in posts:
    if p.visibility == "ONLY_ME":
        continue
    viewers = [
        a for a in actors
        if a.status == "ACTIVE"
        and a is not p.author
        and a.created_dt < CUTOFF
        and (p.gid is None or a.email in group_members_map[p.gid])
    ]
    if not viewers:
        continue

    # Likes (power-law / lognormal natural distribution)
    if p.special in ("spam_nov16", "cheat_nov18", "spam_nov24", "spam_nov28", "cheat_nov30"):
        n_likes = random.choice([0, 0, 1])
    elif p.ptype == "SHARE":
        n_likes = random.randint(1, 5)
    else:
        pop = random.lognormvariate(1.55, 0.55)
        if p.cat == "doc_share":
            pop *= 1.35
        if p.author.tier == "power":
            pop *= 1.3
        age_hours = (CUTOFF - p.dt).total_seconds() / 3600.0
        if age_hours < 24:
            pop *= 0.45 + 0.55 * (age_hours / 24.0)
        n_likes = min(len(viewers), max(1, int(round(pop))))

    pool = list(viewers)
    for _ in range(n_likes):
        u = random.choices(pool, [WEIGHT[x.tier] * (1.8 if x.major == p.author.major else 1.0) for x in pool])[0]
        pool.remove(u)
        lo = max(p.dt, u.created_dt)
        ldt = after_dt(lo, mean_minutes=540, min_gap=4)
        if ldt is not None:
            likes.append((p, u, ldt))

    # Saved posts (mostly helpful doc_share / exam_prep / coding_help)
    if p.cat in ("doc_share", "exam_prep", "coding_help", "career_intern") and p.status == "VISIBLE":
        n_saves = random.choices([0, 1, 2, 3], [45, 30, 17, 8])[0]
        if p.cat == "doc_share":
            n_saves = random.choices([0, 1, 2, 3, 4], [15, 30, 30, 18, 7])[0]
        for u in random.sample(viewers, min(len(viewers), n_saves)):
            sdt = after_dt(max(p.dt, u.created_dt), mean_minutes=900, min_gap=8)
            if sdt is not None:
                saved.append((u, p, sdt))

    # Contextual comments
    if p.special in ("spam_nov16", "cheat_nov18", "spam_nov24", "spam_nov28", "cheat_nov30"):
        continue
    if p.ptype == "SHARE":
        n_cmts = random.choices([0, 1], [70, 30])[0]
        cat_pool = COMMENTS_BY_CAT["doc_share"]
    elif p.special == "misinfo_nov19":
        n_cmts = 2
        cat_pool = [
            "Chưa có thông báo chính thức đâu bạn ơi, chắc tin đồn từ mấy nhóm ngoài thôi.",
            "Mình vừa xem trên cổng đào tạo vẫn giữ nguyên lịch cũ mà, mọi người đừng hoang mang nhé.",
        ]
    else:
        n_cmts = random.choices([0, 1, 2, 3, 4, 5], [14, 24, 28, 19, 10, 5])[0]
        cat_pool = COMMENTS_BY_CAT.get(p.cat, COMMENTS_BY_CAT["campus_life"])

    used_c = set()
    top_cmts = []
    for ci in range(n_cmts):
        u = random.choices(viewers, [WEIGHT[x.tier] * (1.7 if x.major == p.author.major else 1.0) for x in viewers])[0]
        cdt = after_dt(max(p.dt, u.created_dt), mean_minutes=420, min_gap=6)
        if cdt is None:
            continue
        if p.cat == "question_course" and ci == 0:
            # Match specific answer to course if possible
            idx_hint = POST_BANK.index((p.cat, p.ptype, p.course, p.gid, p.tags, p.content)) - 32
            if 0 <= idx_hint < len(COMMENTS_BY_CAT["question_course"]):
                text = COMMENTS_BY_CAT["question_course"][idx_hint]
            else:
                text = random.choice(cat_pool)
        elif p.cat == "coding_help" and ci == 0:
            idx_hint = POST_BANK.index((p.cat, p.ptype, p.course, p.gid, p.tags, p.content)) - 52
            if 0 <= idx_hint < len(COMMENTS_BY_CAT["coding_help"]):
                text = COMMENTS_BY_CAT["coding_help"][idx_hint]
            else:
                text = random.choice(cat_pool)
        else:
            avail_txt = [t for t in cat_pool if t not in used_c]
            text = random.choice(avail_txt or cat_pool)
        used_c.add(text)
        c = Comment()
        c.post = p
        c.author = u
        c.parent = None
        c.content = text
        c.status = "VISIBLE"
        c.anonymous = bool(p.gid is not None and random.random() < 0.08)
        c.dt = cdt
        comments.append(c)
        top_cmts.append(c)

        # Occasional author reply
        if random.random() < 0.34:
            rdt = after_dt(cdt, mean_minutes=180, min_gap=4)
            if rdt is not None:
                rc = Comment()
                rc.post = p
                rc.author = p.author if random.random() < 0.78 else random.choice(viewers)
                rc.parent = c
                rc.content = random.choice(REPLIES_POOL)
                rc.status = "VISIBLE"
                rc.anonymous = False
                rc.dt = rdt
                comments.append(rc)

    # Mark an accepted answer on ~40% of answered QUESTION posts
    if p.ptype == "QUESTION" and top_cmts and p.special is None and random.random() < 0.42:
        accepted_answers.append((p, top_cmts[0]))

# Add 3 targeted comments for moderation cases (Nov 21, Nov 26, Nov 29)
# Pick visible posts on/just before those days
p_for_21 = [p for p in posts if p.special is None and p.status == "VISIBLE" and p.ptype == "QUESTION" and datetime(2026, 11, 20) <= p.dt <= datetime(2026, 11, 21, 14)][0]
toxic_cmt_nov21 = Comment()
toxic_cmt_nov21.post = p_for_21
toxic_cmt_nov21.author = by_email["anh.tranduc@demo.neu.edu.vn"]
toxic_cmt_nov21.parent = None
toxic_cmt_nov21.content = "Hỏi câu cơ bản thế này cũng mang lên đây, không chịu đọc giáo trình mà cứ đi hỏi ăn sẵn."
toxic_cmt_nov21.status = "HIDDEN"
toxic_cmt_nov21.anonymous = False
toxic_cmt_nov21.dt = max(p_for_21.dt + timedelta(minutes=35), datetime(2026, 11, 21, 15, 10, 12))
comments.append(toxic_cmt_nov21)

p_for_26 = [p for p in posts if p.special is None and p.status == "VISIBLE" and datetime(2026, 11, 25) <= p.dt <= datetime(2026, 11, 26, 12)][0]
normal_cmt_nov26 = Comment()
normal_cmt_nov26.post = p_for_26
normal_cmt_nov26.author = by_email["huy.vuduc@demo.neu.edu.vn"]
normal_cmt_nov26.parent = None
normal_cmt_nov26.content = "Theo mình cách làm này chưa tối ưu lắm, bạn nên kiểm tra lại phần điều kiện biên nhé."
normal_cmt_nov26.status = "VISIBLE"
normal_cmt_nov26.anonymous = False
normal_cmt_nov26.dt = max(p_for_26.dt + timedelta(minutes=40), datetime(2026, 11, 26, 13, 25, 44))
comments.append(normal_cmt_nov26)

p_for_29 = [p for p in posts if p.special is None and p.status == "VISIBLE" and datetime(2026, 11, 28) <= p.dt <= datetime(2026, 11, 29, 15)][0]
toxic_cmt_nov29 = Comment()
toxic_cmt_nov29.post = p_for_29
toxic_cmt_nov29.author = by_email["anh.tranduc@demo.neu.edu.vn"]
toxic_cmt_nov29.parent = None
toxic_cmt_nov29.content = "Bài viết nhảm nhí thật sự, đọc mà phí thời gian."
toxic_cmt_nov29.status = "VISIBLE"
toxic_cmt_nov29.anonymous = False
toxic_cmt_nov29.dt = max(p_for_29.dt + timedelta(minutes=30), datetime(2026, 11, 29, 16, 42, 19))
comments.append(toxic_cmt_nov29)

comments.sort(key=lambda c: c.dt)
for k, c in enumerate(comments, start=1):
    c.k = k

# ---------------------------------------------------------------------------
# Friendships & follows for new November users
# ---------------------------------------------------------------------------
friendships = []  # (sender, receiver, status, created_dt, accepted_dt)
follows = []      # (follower, following, created_dt)
seen_pairs = set()

for a in new_actors:
    if a.status != "ACTIVE":
        continue
    cands = [x for x in actors if x is not a and x.status == "ACTIVE" and x.created_dt < CUTOFF - timedelta(hours=3)]
    # Weight by major/cohort affinity
    w_cands = [
        1.0 + (3.0 if x.major == a.major else 0.0) + (1.8 if x.cohort == a.cohort else 0.0)
        for x in cands
    ]
    n_fr = random.randint(1, 3)
    for _ in range(n_fr):
        other = random.choices(cands, w_cands)[0]
        pair = tuple(sorted([a.email, other.email]))
        if pair in seen_pairs:
            continue
        seen_pairs.add(pair)
        lo = max(a.created_dt, other.created_dt)
        fdt = after_dt(lo, mean_minutes=1200, min_gap=20)
        if fdt is None:
            continue
        accepted = random.random() < 0.78
        adt = after_dt(fdt, mean_minutes=360, min_gap=10) if accepted else None
        st = "ACCEPTED" if adt is not None else "PENDING"
        sender, receiver = (a, other) if random.random() < 0.65 else (other, a)
        friendships.append((sender, receiver, st, fdt, adt))

    # 1-2 follows (power users or same-major peers)
    power_peers = [x for x in actors if x is not a and x.status == "ACTIVE" and (x.tier == "power" or x.major == a.major)]
    for target in random.sample(power_peers, min(len(power_peers), random.randint(1, 2))):
        lo = max(a.created_dt, target.created_dt)
        fdt = after_dt(lo, mean_minutes=900, min_gap=10)
        if fdt is not None:
            follows.append((a, target, fdt))

# ---------------------------------------------------------------------------
# 11 realistic reports scattered across Nov 16, 18, 19, 21, 24, 26, 28, 29, 30
# ---------------------------------------------------------------------------
class Report:
    pass


reports = []
admin_logs = []  # (action, target_type, target_kind, target_ref, report_k, note, dt)


def pick_reporter(exclude_emails, before_dt):
    cands = [a for a in actors if a.status == "ACTIVE" and a.email not in exclude_emails and a.created_dt + timedelta(hours=1) < before_dt]
    return random.choices(cands, [WEIGHT[x.tier] + 0.4 for x in cands])[0]


def make_report(tt, target_kind, target_ref, owner_actor, reason, desc, status, dt, handled_dt=None, note=None, measures=()):
    r = Report()
    r.tt = tt
    r.target_kind = target_kind  # 'post', 'cmt', 'acc'
    r.target_ref = target_ref    # key (int for post/cmt, email for acc)
    r.owner = owner_actor
    r.reason = reason
    r.desc = desc
    r.status = status
    r.dt = dt
    r.handled_dt = handled_dt
    r.note = note
    r.measures = measures
    used = {x.reporter.email for x in reports if x.target_kind == target_kind and x.target_ref == target_ref}
    used.add(owner_actor.email)
    r.reporter = pick_reporter(used, dt)
    reports.append(r)
    return r


# Nov 16: spam post -> RESOLVED (HIDE_POST)
r1 = make_report(
    "POST", "post", sp_nov16.k, sp_nov16.author, "SPAM",
    "Bài quảng cáo dịch vụ tăng tương tác không liên quan đến học tập",
    "RESOLVED", datetime(2026, 11, 16, 15, 48, 20),
    datetime(2026, 11, 16, 18, 12, 5),
    "Quảng cáo dịch vụ thương mại, spam trên bảng tin chung",
    ("HIDE_POST",),
)

# Nov 18: academic dishonesty post -> 2 reports, RESOLVED (HIDE_POST + WARN_USER)
r2 = make_report(
    "POST", "post", sp_nov18.k, sp_nov18.author, "ACADEMIC_DISHONESTY",
    "Quảng cáo làm thuê bài tập lớn và báo cáo thực tập",
    "RESOLVED", datetime(2026, 11, 18, 20, 15, 9),
    datetime(2026, 11, 18, 22, 5, 31),
    "Vi phạm liêm chính học thuật: quảng cáo dịch vụ làm bài hộ",
    ("HIDE_POST", "WARN_USER"),
)
r3 = make_report(
    "POST", "post", sp_nov18.k, sp_nov18.author, "ACADEMIC_DISHONESTY",
    None,
    "RESOLVED", datetime(2026, 11, 18, 21, 3, 44),
    datetime(2026, 11, 18, 22, 5, 31),
    "Vi phạm liêm chính học thuật: quảng cáo dịch vụ làm bài hộ",
    (),  # duplicate report closed along with r2
)

# Nov 19: misinformation rumor question -> REJECTED
r4 = make_report(
    "POST", "post", sp_nov19.k, sp_nov19.author, "MISINFORMATION",
    "Thông tin lùi lịch thi chưa được xác thực",
    "REJECTED", datetime(2026, 11, 19, 11, 32, 15),
    datetime(2026, 11, 19, 14, 40, 2),
    "Người dùng chỉ đặt câu hỏi kiểm chứng thông tin, không phát tán tin giả",
)

# Nov 21: harassment comment -> RESOLVED (HIDE_COMMENT + WARN_USER)
r5 = make_report(
    "COMMENT", "cmt", toxic_cmt_nov21.k, toxic_cmt_nov21.author, "HARASSMENT",
    "Bình luận mỉa mai, thiếu tôn trọng người đặt câu hỏi",
    "RESOLVED", datetime(2026, 11, 21, 16, 4, 38),
    datetime(2026, 11, 21, 19, 18, 45),
    "Ngôn từ thiếu chuẩn mực, xúc phạm sinh viên khác",
    ("HIDE_COMMENT", "WARN_USER"),
)

# Nov 24: spam post + spam user -> RESOLVED (HIDE_POST + LOCK_ACCOUNT)
r6 = make_report(
    "POST", "post", sp_nov24.k, nov_spammer, "SPAM",
    "Dấu hiệu lừa đảo tuyển CTV đánh máy dẫn link ngoài",
    "RESOLVED", datetime(2026, 11, 24, 9, 44, 12),
    datetime(2026, 11, 24, 11, 20, 17),
    "Nội dung lừa đảo việc làm, đã ẩn bài viết",
    ("HIDE_POST",),
)
r7 = make_report(
    "USER", "acc", nov_spammer.email, nov_spammer, "SPAM",
    "Tài khoản mới lập chỉ để đăng tin lừa đảo",
    "RESOLVED", datetime(2026, 11, 24, 10, 19, 51),
    datetime(2026, 11, 24, 11, 22, 3),
    "Tài khoản tạo ra với mục đích phát tán spam/lừa đảo",
    ("LOCK_ACCOUNT",),
)

# Nov 26: normal constructive comment -> REJECTED
r8 = make_report(
    "COMMENT", "cmt", normal_cmt_nov26.k, normal_cmt_nov26.author, "INAPPROPRIATE",
    "Bình luận chê bài của mình",
    "REJECTED", datetime(2026, 11, 26, 14, 12, 8),
    datetime(2026, 11, 26, 17, 5, 29),
    "Bình luận góp ý mang tính xây dựng, không vi phạm quy định",
)

# Nov 28, 29, 30: recent PENDING reports waiting for admin action
r9 = make_report(
    "POST", "post", sp_nov28.k, sp_nov28.author, "SPAM",
    "Mua bán tài khoản dùng chung trên diễn đàn học tập",
    "PENDING", datetime(2026, 11, 28, 17, 35, 14),
)
r10 = make_report(
    "COMMENT", "cmt", toxic_cmt_nov29.k, toxic_cmt_nov29.author, "HARASSMENT",
    "Bình luận công kích, lời lẽ khó nghe",
    "PENDING", datetime(2026, 11, 29, 18, 11, 47),
)
r11 = make_report(
    "POST", "post", sp_nov30.k, sp_nov30.author, "ACADEMIC_DISHONESTY",
    "Rao bán bộ đáp án đề thi",
    "PENDING", datetime(2026, 11, 30, 12, 16, 40),
)

reports.sort(key=lambda r: r.dt)
for k, r in enumerate(reports, start=1):
    r.k = k

for r in sorted([x for x in reports if x.status != "PENDING" and (x.measures or x.status == "REJECTED")], key=lambda x: x.handled_dt):
    if r.status == "REJECTED":
        admin_logs.append(("REJECT_REPORT", "REPORT", "rep", r.k, r.k, r.note, r.handled_dt))
        continue
    for m in r.measures:
        if m == "HIDE_POST":
            admin_logs.append(("HIDE_POST", "POST", "post", r.target_ref, r.k, r.note, r.handled_dt))
        elif m == "HIDE_COMMENT":
            admin_logs.append(("HIDE_COMMENT", "COMMENT", "cmt", r.target_ref, r.k, r.note, r.handled_dt))
        elif m == "WARN_USER":
            admin_logs.append(("WARN_USER", "USER", "acc", r.owner.email, r.k, r.note, r.handled_dt))
        elif m == "LOCK_ACCOUNT":
            admin_logs.append(("LOCK_ACCOUNT", "USER", "acc", r.owner.email, r.k, r.note, r.handled_dt))
    admin_logs.append(("RESOLVE_REPORT", "REPORT", "rep", r.k, r.k, r.note, r.handled_dt))

# ---------------------------------------------------------------------------
# Notifications (consistent with likes, comments, friendships, reports)
# ---------------------------------------------------------------------------
notifications = []  # (recipient_email, actor_email_or_None, type, target_type, target_kind, target_ref, content, is_read, dt)


def add_notif(rec_email, actor_email, ntype, ttype, tkind, tref, content, dt):
    if actor_email is not None and actor_email == rec_email:
        return
    age_hours = (CUTOFF - dt).total_seconds() / 3600.0
    is_read = age_hours > 48 or (age_hours > 12 and random.random() < 0.65)
    notifications.append((rec_email, actor_email, ntype, ttype, tkind, tref, content[:500], is_read, dt))


def preview(s):
    return s if len(s) <= 50 else s[:50] + "…"


for s, r, st, fdt, adt in friendships:
    if st == "PENDING":
        add_notif(r.email, s.email, "FRIEND_REQUEST", "USER", "acc", s.email, "đã gửi cho bạn lời mời kết bạn", fdt)
    else:
        add_notif(s.email, r.email, "FRIEND_ACCEPTED", "USER", "acc", r.email, "đã chấp nhận lời mời kết bạn của bạn", adt)

for f, t_, fdt in follows:
    add_notif(t_.email, f.email, "FOLLOW", "USER", "acc", f.email, "đã bắt đầu theo dõi bạn", fdt)

for p, u, ldt in likes:
    add_notif(p.author.email, u.email, "LIKE", "POST", "post", p.k, "đã thích bài viết của bạn", ldt)

for c in comments:
    p = c.post
    actor_e = None if c.anonymous else c.author.email
    prefix = "Một thành viên ẩn danh " if c.anonymous else ""
    if c.parent is not None:
        add_notif(c.parent.author.email, actor_e, "REPLY", "POST", "post", p.k,
                  prefix + "đã trả lời bình luận của bạn: " + preview(c.content), c.dt)
    if c.parent is None or c.parent.author.email != p.author.email:
        add_notif(p.author.email, actor_e, "COMMENT", "POST", "post", p.k,
                  prefix + "đã bình luận về bài viết của bạn: " + preview(c.content), c.dt)

for sp in share_posts:
    add_notif(sp.original.author.email, sp.author.email, "SHARE", "POST", "post", sp.original.k,
              "đã chia sẻ bài viết của bạn", sp.dt)

LABELS = {"POST": "một bài viết", "COMMENT": "một bình luận", "USER": "một tài khoản"}
for r in reports:
    if r.status == "PENDING":
        continue
    if r.status == "REJECTED":
        tk = ("POST", "post", normal_cmt_nov26.post.k) if r.tt == "COMMENT" else ("POST", "post", r.target_ref)
        add_notif(r.reporter.email, None, "REPORT_RESULT", tk[0], tk[1], tk[2],
                  f"Báo cáo của bạn về {LABELS[r.tt]} đã được xem xét: chưa phát hiện vi phạm.", r.handled_dt)
    else:
        add_notif(r.reporter.email, None, "REPORT_RESULT", "REPORT", "rep", r.k,
                  f"Báo cáo của bạn về {LABELS[r.tt]} đã được xử lý: nội dung vi phạm đã bị xử lý theo quy định.", r.handled_dt)

notifications.sort(key=lambda x: x[8])

# ---------------------------------------------------------------------------
# Emit SQL
# ---------------------------------------------------------------------------
new_emails_sql = ", ".join(q(a.email) for a in new_actors)
out = []
emit = out.append

emit(f"""-- =====================================================================
-- Supplementary organic data for November 2026 (2026-11-01 to 2026-11-30).
-- GENERATED by generate_nov_supplement.py — preserves all Sep, Oct, and Nov 1-14 data.
--
-- Adds: {len(new_actors)} new student accounts (@st.neu.edu.vn, password Demo@12345),
--       {len(posts)} posts, {len(comments)} comments, {len(likes)} likes, {len(saved)} saved posts,
--       {len(friendships)} friendships, {len(follows)} follows, {len(group_joins)} group joins,
--       {len(reports)} reports, {len(admin_logs)} admin logs, {len(notifications)} notifications.
-- =====================================================================

BEGIN;

SET LOCAL TIME ZONE 'Asia/Ho_Chi_Minh';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM accounts WHERE role = 'ADMIN') THEN
        RAISE EXCEPTION 'No admin account yet: start the backend once, then run this script again';
    END IF;
END $$;

-- ---------------------------------------------------------------------
-- 1. Idempotent cleanup of any previous run of this November supplement
--    (Never touches Sep/Oct/Nov 1-14 data or manual test accounts)
-- ---------------------------------------------------------------------
CREATE TEMP TABLE s_acc ON COMMIT DROP AS
    SELECT id FROM accounts WHERE email IN ({new_emails_sql});

CREATE TEMP TABLE s_post ON COMMIT DROP AS
    SELECT id FROM posts
    WHERE author_id IN (SELECT id FROM s_acc)
       OR (created_at >= TIMESTAMP '2026-11-15 00:00:00'
           AND author_id IN (SELECT id FROM accounts WHERE email LIKE '%@demo.neu.edu.vn'));
INSERT INTO s_post
    SELECT id FROM posts
    WHERE original_post_id IN (SELECT id FROM s_post) AND id NOT IN (SELECT id FROM s_post);

CREATE TEMP TABLE s_cmt ON COMMIT DROP AS
    WITH RECURSIVE c AS (
        SELECT id FROM comments
        WHERE author_id IN (SELECT id FROM s_acc)
           OR post_id IN (SELECT id FROM s_post)
           OR (created_at >= TIMESTAMP '2026-11-15 00:00:00'
               AND author_id IN (SELECT id FROM accounts WHERE email LIKE '%@demo.neu.edu.vn'))
        UNION
        SELECT x.id FROM comments x JOIN c ON x.parent_id = c.id
    )
    SELECT id FROM c;

CREATE TEMP TABLE s_rep ON COMMIT DROP AS
    SELECT id FROM reports
    WHERE reporter_id IN (SELECT id FROM s_acc)
       OR (target_type = 'USER'    AND target_id IN (SELECT id FROM s_acc))
       OR (target_type = 'POST'    AND target_id IN (SELECT id FROM s_post))
       OR (target_type = 'COMMENT' AND target_id IN (SELECT id FROM s_cmt))
       OR (created_at >= TIMESTAMP '2026-11-15 00:00:00'
           AND reporter_id IN (SELECT id FROM accounts WHERE email LIKE '%@demo.neu.edu.vn'));

DELETE FROM admin_logs WHERE report_id IN (SELECT id FROM s_rep)
    OR (target_type = 'REPORT'  AND target_id IN (SELECT id FROM s_rep))
    OR (target_type = 'USER'    AND target_id IN (SELECT id FROM s_acc))
    OR (target_type = 'POST'    AND target_id IN (SELECT id FROM s_post))
    OR (target_type = 'COMMENT' AND target_id IN (SELECT id FROM s_cmt));

DELETE FROM notifications WHERE recipient_id IN (SELECT id FROM s_acc)
    OR actor_id IN (SELECT id FROM s_acc)
    OR (target_type = 'POST'   AND target_id IN (SELECT id FROM s_post))
    OR (target_type = 'USER'   AND target_id IN (SELECT id FROM s_acc))
    OR (target_type = 'REPORT' AND target_id IN (SELECT id FROM s_rep));

DELETE FROM reports WHERE id IN (SELECT id FROM s_rep);
UPDATE posts SET accepted_comment_id = NULL WHERE id IN (SELECT id FROM s_post) OR accepted_comment_id IN (SELECT id FROM s_cmt);
DELETE FROM comments WHERE id IN (SELECT id FROM s_cmt);
DELETE FROM posts WHERE id IN (SELECT id FROM s_post) AND original_post_id IS NOT NULL;
DELETE FROM posts WHERE id IN (SELECT id FROM s_post);
DELETE FROM accounts WHERE id IN (SELECT id FROM s_acc);

-- ---------------------------------------------------------------------
-- 2. Allocate sequential IDs for new entities
-- ---------------------------------------------------------------------
CREATE TEMP TABLE m (kind text, k int, id bigint, PRIMARY KEY (kind, k)) ON COMMIT DROP;
INSERT INTO m SELECT 'acc',  k, nextval(pg_get_serial_sequence('accounts', 'id')) FROM generate_series(1, {len(new_actors)}) k;
INSERT INTO m SELECT 'post', k, nextval(pg_get_serial_sequence('posts', 'id'))    FROM generate_series(1, {len(posts)}) k;
INSERT INTO m SELECT 'cmt',  k, nextval(pg_get_serial_sequence('comments', 'id')) FROM generate_series(1, {len(comments)}) k;
INSERT INTO m SELECT 'rep',  k, nextval(pg_get_serial_sequence('reports', 'id'))  FROM generate_series(1, {len(reports)}) k;
""")

# 3. Accounts & Profiles
acc_rows = []
for idx, a in enumerate(new_actors, start=1):
    _, full_name, code, major, cohort, suffix, vis, status, bio = a.spec
    cls_name = f"{major} {cohort}{suffix}"
    acc_rows.append([
        str(idx), q(a.email), q(status), fmt_ts(a.created_dt),
        q(full_name), q(code), q(bio), q(major), q(cls_name), str(cohort), q(vis)
    ])

emit(f"""-- ---------------------------------------------------------------------
-- 3. New student accounts and profiles
-- ---------------------------------------------------------------------
CREATE TEMP TABLE v_user ON COMMIT DROP AS SELECT * FROM (VALUES
{values(acc_rows)}
) v(k, email, status, ts, full_name, student_code, bio, major, class_name, cohort, visibility);

INSERT INTO accounts (id, email, password_hash, role, status, created_at, updated_at)
SELECT m.id, v.email, {q(PASSWORD_HASH)}, 'USER', v.status, v.ts, NULL
FROM v_user v JOIN m ON m.kind = 'acc' AND m.k = v.k;

INSERT INTO profiles (account_id, full_name, student_code, avatar_url, bio, major_id, class_name, cohort, visibility, updated_at)
SELECT m.id, v.full_name, v.student_code, NULL, v.bio, mj.id, v.class_name, v.cohort, v.visibility, v.ts
FROM v_user v
JOIN m ON m.kind = 'acc' AND m.k = v.k
JOIN majors mj ON mj.code = v.major;
""")

# 4. Group joins
if group_joins:
    gj_rows = [[str(gid), q(a.email), fmt_ts(jdt)] for gid, a, jdt in group_joins]
    emit(f"""-- ---------------------------------------------------------------------
-- 4. New users joining existing active study groups
-- ---------------------------------------------------------------------
INSERT INTO group_members (group_id, account_id, role, status, joined_at)
SELECT v.gid, a.id, 'MEMBER', 'JOINED', v.ts
FROM (VALUES
{values(gj_rows)}
) v(gid, email, ts)
JOIN accounts a ON a.email = v.email
ON CONFLICT DO NOTHING;
""")

# 5. Friendships & follows
if friendships:
    fr_rows = [[q(s.email), q(r.email), q(st), fmt_ts(fdt), fmt_ts(adt) if adt else "NULL::timestamp"]
               for s, r, st, fdt, adt in friendships]
    emit(f"""-- ---------------------------------------------------------------------
-- 5. Friendships and follows
-- ---------------------------------------------------------------------
INSERT INTO friendships (sender_id, receiver_id, status, created_at, accepted_at)
SELECT s.id, r.id, v.status, v.ts, v.tsa
FROM (VALUES
{values(fr_rows)}
) v(se, re, status, ts, tsa)
JOIN accounts s ON s.email = v.se
JOIN accounts r ON r.email = v.re
WHERE NOT EXISTS (
    SELECT 1 FROM friendships f
    WHERE (f.sender_id = s.id AND f.receiver_id = r.id)
       OR (f.sender_id = r.id AND f.receiver_id = s.id)
);
""")

if follows:
    fl_rows = [[q(f.email), q(t_.email), fmt_ts(fdt)] for f, t_, fdt in follows]
    emit(f"""INSERT INTO follows (follower_id, following_id, created_at)
SELECT a.id, b.id, v.ts
FROM (VALUES
{values(fl_rows)}
) v(fe, te, ts)
JOIN accounts a ON a.email = v.fe
JOIN accounts b ON b.email = v.te
ON CONFLICT DO NOTHING;
""")

# 6. Posts and tags
p_rows = []
for p in posts:
    course_sql = q(p.course) + ("::text" if p.k == 1 else "")
    p_rows.append([
        str(p.k), q(p.author.email), course_sql, n(p.gid), n(p.original.k if p.original else None),
        q(p.ptype), q(p.content), q(p.visibility), q(p.status), b(p.anonymous), fmt_ts(p.dt)
    ])

emit(f"""-- ---------------------------------------------------------------------
-- 6. Posts and post tags
-- ---------------------------------------------------------------------
INSERT INTO posts (id, author_id, course_id, group_id, original_post_id, post_type, content, visibility, status, is_anonymous, created_at, updated_at)
SELECT mp.id, a.id, c.id, v.gid, mo.id, v.ptype, v.content, v.visibility, v.status, v.anon, v.ts, NULL
FROM (VALUES
{values(p_rows)}
) v(k, author_email, course, gid, orig_k, ptype, content, visibility, status, anon, ts)
JOIN m mp ON mp.kind = 'post' AND mp.k = v.k
JOIN accounts a ON a.email = v.author_email
LEFT JOIN courses c ON c.code = v.course
LEFT JOIN m mo ON mo.kind = 'post' AND mo.k = v.orig_k
ORDER BY v.k;
""")

tag_rows = [[str(p.k), q(tag)] for p in posts for tag in dict.fromkeys(p.tags)]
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

# 7. Comments, accepted answers, likes, saved posts
c_rows = []
for c in comments:
    c_rows.append([
        str(c.k), str(c.post.k), q(c.author.email), n(c.parent.k if c.parent else None),
        q(c.content), q(c.status), b(c.anonymous), fmt_ts(c.dt)
    ])

emit(f"""-- ---------------------------------------------------------------------
-- 7. Comments, likes, saved posts
-- ---------------------------------------------------------------------
INSERT INTO comments (id, post_id, author_id, parent_id, content, status, is_anonymous, created_at, updated_at)
SELECT mc.id, mp.id, a.id, mpr.id, v.content, v.status, v.anon, v.ts, NULL
FROM (VALUES
{values(c_rows)}
) v(k, pk, author_email, parent_k, content, status, anon, ts)
JOIN m mc ON mc.kind = 'cmt' AND mc.k = v.k
JOIN m mp ON mp.kind = 'post' AND mp.k = v.pk
JOIN accounts a ON a.email = v.author_email
LEFT JOIN m mpr ON mpr.kind = 'cmt' AND mpr.k = v.parent_k
ORDER BY v.k;
""")

if accepted_answers:
    aa_rows = [[str(p.k), str(c.k)] for p, c in accepted_answers]
    emit(f"""UPDATE posts p
SET accepted_comment_id = mc.id
FROM (VALUES
{values(aa_rows)}
) v(pk, ck)
JOIN m mp ON mp.kind = 'post' AND mp.k = v.pk
JOIN m mc ON mc.kind = 'cmt' AND mc.k = v.ck
WHERE p.id = mp.id;
""")

l_rows = [[str(p.k), q(u.email), fmt_ts(ldt)] for p, u, ldt in likes]
emit(f"""INSERT INTO post_likes (post_id, account_id, created_at)
SELECT mp.id, a.id, v.ts
FROM (VALUES
{values(l_rows)}
) v(pk, email, ts)
JOIN m mp ON mp.kind = 'post' AND mp.k = v.pk
JOIN accounts a ON a.email = v.email
ON CONFLICT DO NOTHING;
""")

if saved:
    sv_rows = [[q(u.email), str(p.k), fmt_ts(sdt)] for u, p, sdt in saved]
    emit(f"""INSERT INTO saved_posts (account_id, post_id, created_at)
SELECT a.id, mp.id, v.ts
FROM (VALUES
{values(sv_rows)}
) v(email, pk, ts)
JOIN accounts a ON a.email = v.email
JOIN m mp ON mp.kind = 'post' AND mp.k = v.pk
ON CONFLICT DO NOTHING;
""")

# 8. Reports and admin logs
r_rows = []
for r in reports:
    t_int = str(r.target_ref) if isinstance(r.target_ref, int) else "NULL::int"
    t_email = q(r.target_ref) if isinstance(r.target_ref, str) else "NULL::text"
    r_rows.append([
        str(r.k), q(r.reporter.email), q(r.tt), q(r.target_kind), t_int, t_email,
        q(r.reason), q(r.desc), q(r.status), q(r.note), fmt_ts(r.dt),
        fmt_ts(r.handled_dt) if r.handled_dt else "NULL::timestamp"
    ])

emit(f"""-- ---------------------------------------------------------------------
-- 8. Reports and admin logs
-- ---------------------------------------------------------------------
INSERT INTO reports (id, reporter_id, target_type, target_id, reason, description, status, handler_id, note, created_at, handled_at)
SELECT mr.id, a.id, v.tt,
       COALESCE(mt.id, ta.id),
       v.reason, v.description, v.status,
       CASE WHEN v.status <> 'PENDING' THEN (SELECT id FROM accounts WHERE role = 'ADMIN' ORDER BY id LIMIT 1) END,
       v.note, v.ts, v.tsh
FROM (VALUES
{values(r_rows)}
) v(k, rep_email, tt, tkind, tk, temail, reason, description, status, note, ts, tsh)
JOIN m mr ON mr.kind = 'rep' AND mr.k = v.k
JOIN accounts a ON a.email = v.rep_email
LEFT JOIN m mt ON mt.kind = v.tkind AND mt.k = v.tk
LEFT JOIN accounts ta ON ta.email = v.temail
ORDER BY v.k;
""")

al_rows = []
for action, tt, tkind, tref, rk, note, dt in admin_logs:
    t_int = str(tref) if isinstance(tref, int) else "NULL::int"
    t_email = q(tref) if isinstance(tref, str) else "NULL::text"
    al_rows.append([q(action), q(tt), q(tkind), t_int, t_email, str(rk), q(note), fmt_ts(dt)])

emit(f"""INSERT INTO admin_logs (admin_id, action, target_type, target_id, report_id, note, created_at)
SELECT (SELECT id FROM accounts WHERE role = 'ADMIN' ORDER BY id LIMIT 1),
       v.action, v.tt, COALESCE(mt.id, ta.id), mr.id, v.note, v.ts
FROM (VALUES
{values(al_rows)}
) v(action, tt, tkind, tk, temail, rk, note, ts)
JOIN m mr ON mr.kind = 'rep' AND mr.k = v.rk
LEFT JOIN m mt ON mt.kind = v.tkind AND mt.k = v.tk
LEFT JOIN accounts ta ON ta.email = v.temail
ORDER BY v.ts;
""")

# 9. Notifications
n_rows = []
for rec_e, act_e, ntype, ttype, tkind, tref, content, is_read, dt in notifications:
    t_int = str(tref) if isinstance(tref, int) else "NULL::int"
    t_email = q(tref) if isinstance(tref, str) else "NULL::text"
    n_rows.append([
        q(rec_e), q(act_e), q(ntype), q(ttype), q(tkind), t_int, t_email,
        q(content), b(is_read), fmt_ts(dt)
    ])

emit(f"""-- ---------------------------------------------------------------------
-- 9. Notifications
-- ---------------------------------------------------------------------
INSERT INTO notifications (recipient_id, actor_id, type, target_type, target_id, content, is_read, created_at)
SELECT rec.id, act.id, v.ntype, v.ttype, COALESCE(mt.id, ta.id), v.content, v.is_read, v.ts
FROM (VALUES
{values(n_rows)}
) v(rec_e, act_e, ntype, ttype, tkind, tk, temail, content, is_read, ts)
JOIN accounts rec ON rec.email = v.rec_e
LEFT JOIN accounts act ON act.email = v.act_e
LEFT JOIN m mt ON mt.kind = v.tkind AND mt.k = v.tk
LEFT JOIN accounts ta ON ta.email = v.temail
ORDER BY v.ts;

COMMIT;
""")

target = Path(__file__).with_name("nov_supplement.sql")
target.write_text("\n".join(out), encoding="utf-8", newline="\n")

print(f"Wrote {target}")
print(f"new_users={len(new_actors)} posts={len(posts)} comments={len(comments)} likes={len(likes)} saves={len(saved)}")
print(f"friendships={len(friendships)} follows={len(follows)} group_joins={len(group_joins)} reports={len(reports)} logs={len(admin_logs)} notifs={len(notifications)}")
