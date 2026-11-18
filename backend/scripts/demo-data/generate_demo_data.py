"""
Generates demo_data.sql: about 50 students and two months of activity for the NEU social network.

    python generate_demo_data.py            # writes demo_data.sql next to this file

The SQL is re-runnable. It first deletes every account on @demo.neu.edu.vn (and everything they
own), then inserts the data again with timestamps relative to the moment it runs, so the dashboard
always shows recent activity. The random seed is fixed, so the same script gives the same data.

Run order: start the backend once (Flyway + AdminInitializer), then load the SQL:
    docker exec -i neu-social-db psql -U neu -d neu_social -v ON_ERROR_STOP=1 < demo_data.sql
"""
import random
import sys
import unicodedata
from pathlib import Path

random.seed(20261114)
sys.stdout.reconfigure(encoding="utf-8")

DAYS = 60                       # time span of the data
DAY = 1440                      # minutes
NOW_T = DAYS * DAY + DAY - 1    # last minute of "today"
DOMAIN = "demo.neu.edu.vn"
PASSWORD = "Demo@12345"
PASSWORD_HASH = "$2a$10$e9nGDsBXC6hQJRXI79X.Xe9Dw1pOeeVHE8VfHX9dWgrpta.Wc5F3O"  # BCrypt of PASSWORD

# ---------------------------------------------------------------------------
# Time model. A time is an int t = day * 1440 + minute, day 0 = 60 days ago, day 60 = today.
# SQL turns it into a timestamp with pg_temp.ts(t); today's minutes are scaled to the part of
# the day that has already passed, so nothing ends up in the future.
# ---------------------------------------------------------------------------

HOUR_WEIGHTS = [0, 0, 0, 0, 0, 0, 0.3, 1, 2, 3, 3, 2.5, 2, 2, 2.5, 3, 2.5, 2, 2, 2.5, 3.5, 4, 3.5, 2]


def rand_minute():
    h = random.choices(range(24), HOUR_WEIGHTS)[0]
    return h * 60 + random.randrange(60)


def at_day(day):
    return day * DAY + rand_minute()


def daytime(t):
    """Move night-time events (00:00-06:30) to the morning of the same day."""
    m = t % DAY
    if m < 390:
        t = t - m + 420 + random.randrange(120)
    return t


def after(lo, mean_minutes, min_gap=2, clamp=False):
    """A time after lo, exponentially distributed. None if it would fall after now."""
    t = daytime(lo + min_gap + int(random.expovariate(1 / mean_minutes)))
    if t > NOW_T:
        if not clamp:
            return None
        t = random.randint(lo + 1, NOW_T) if lo < NOW_T else NOW_T
    return max(t, lo + 1)


def ramp_day(lo_day):
    """A day >= lo_day, more likely closer to today (activity grows over the period)."""
    days = list(range(lo_day, DAYS + 1))
    weights = [1 + 1.6 * d / DAYS for d in days]
    return random.choices(days, weights)[0]


# ---------------------------------------------------------------------------
# SQL helpers
# ---------------------------------------------------------------------------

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


def slug(s):
    s = s.replace("Đ", "D").replace("đ", "d")
    s = unicodedata.normalize("NFD", s)
    return "".join(c for c in s if unicodedata.category(c) != "Mn").lower()


# ---------------------------------------------------------------------------
# Reference data (matches V3__seed_data.sql + V16__replace_course_cnpm.sql)
# ---------------------------------------------------------------------------

COURSES = {
    "NMLT": "Nhập môn lập trình", "CTDL": "Cấu trúc dữ liệu và giải thuật", "LTJAVA": "Lập trình Java",
    "LTWEB": "Lập trình web", "MMT": "Mạng máy tính", "HDH": "Hệ điều hành", "CNTT1118": "Phân tích và thiết kế thuật toán",
    "CSDL": "Cơ sở dữ liệu", "PTTK": "Phân tích và thiết kế hệ thống thông tin",
    "ERP": "Hệ thống hoạch định nguồn lực doanh nghiệp", "TMDT": "Thương mại điện tử", "HM": "Học máy",
    "PTDL": "Phân tích dữ liệu", "NMTTNT": "Nhập môn trí tuệ nhân tạo", "TCC": "Toán cao cấp",
    "TRR": "Toán rời rạc", "XSTK": "Lý thuyết xác suất và thống kê toán",
}
MAJOR_COURSES = {
    "CNTT": ["NMLT", "CTDL", "LTJAVA", "LTWEB", "MMT", "HDH", "CNTT1118", "CSDL", "XSTK", "TCC"],
    "KHMT": ["CTDL", "TRR", "HDH", "MMT", "NMTTNT", "LTJAVA", "HM", "XSTK", "TCC"],
    "HTTTQL": ["CSDL", "PTTK", "ERP", "TMDT", "LTWEB", "XSTK", "TCC"],
    "KHDL": ["HM", "PTDL", "NMTTNT", "XSTK", "CSDL", "TCC", "CTDL"],
    "TKT": ["TCC", "XSTK", "PTDL", "TRR", "HM"],
}
MAJORS = ["CNTT", "KHMT", "HTTTQL", "KHDL", "TKT"]

# ---------------------------------------------------------------------------
# Users: 10 per major, cohorts 64-67 (every major and cohort has >= 8 people)
# ---------------------------------------------------------------------------

NAMES = [
    # CNTT
    "Nguyễn Minh Đức", "Trần Thu Hà", "Lê Hoàng Nam", "Phạm Ngọc Anh", "Vũ Đức Huy",
    "Đỗ Thị Lan", "Bùi Quang Khải", "Hoàng Mai Phương", "Ngô Gia Bảo", "Đặng Khánh Linh",
    # KHMT
    "Phan Tuấn Kiệt", "Trịnh Thùy Dương", "Lý Minh Khoa", "Đinh Bảo Ngọc", "Cao Văn Long",
    "Mai Hải Yến", "Tạ Quốc Việt", "Lưu Phương Thảo", "Hồ Đức Mạnh", "Chu Ngọc Ánh",
    # HTTTQL
    "Nguyễn Thị Hồng Nhung", "Trần Đức Anh", "Lê Thảo Vy", "Phạm Văn Toàn", "Vương Thị Mai",
    "Dương Minh Quân", "Hà Thu Trang", "Kiều Tiến Đạt", "Tô Hoài An", "Lâm Quỳnh Như",
    # KHDL
    "Nguyễn Hải Đăng", "Trần Minh Châu", "Lê Quang Vinh", "Phạm Thanh Tâm", "Đoàn Thị Hương",
    "Bùi Gia Huy", "Hoàng Khánh Vy", "Nghiêm Xuân Thắng", "Đào Phương Uyên", "Lương Thế Vinh",
    # TKT
    "Nguyễn Thùy Linh", "Trần Hữu Phước", "Lê Ngọc Hân", "Phùng Văn Hậu", "Võ Thị Kim Oanh",
    "Đặng Hoàng Long", "Hứa Minh Tú", "Thái Bảo Trâm", "Quách Gia Hưng", "La Thị Ngân",
]
COHORT_PATTERN = [64, 64, 65, 65, 65, 66, 66, 66, 67, 67]

# index into NAMES -> tier. Power users post/comment a lot; "idle" barely use the app;
# "new" signed up in the last week (all freshmen, K67).
POWER = {2, 12, 25, 31}           # Lê Hoàng Nam, Lý Minh Khoa, Dương Minh Quân, Trần Minh Châu
IDLE = {7, 16, 23, 29, 36, 44, 47}
NEW = {8, 19, 39, 48}
INACTIVE_NEW = 48                 # registered but never activated the account
SPAMMER = 34                      # Đoàn Thị Hương: spam posts, gets locked
TOXIC = 21                        # Trần Đức Anh: rude comments, gets a warning
CHEATER = 17                      # Lưu Phương Thảo: sells exam answers, gets a warning; owns the locked group

BIOS = [
    "Thích code dạo và cà phê sữa đá ☕", "Đang học Spring Boot và React", "Mục tiêu GPA 3.6+ kỳ này",
    "Sinh viên năm nhất, mong được mọi người giúp đỡ", "Thành viên CLB Lập trình NEU",
    "Data is the new oil 📊", "Đang tìm chỗ thực tập Backend", "Yêu Toán, ghét deadline",
    "Team Python 🐍", "Chạy deadline là đam mê", "Hay hỏi bài, hay share tài liệu",
    "Fan cứng của Excel và Power BI", "Học để đi làm, làm để đi du lịch", "NEU 💙",
    "Đang ôn IELTS song song với học chuyên ngành", "Thực tập sinh tại một công ty fintech",
]


class User:
    pass


users = []
for i, name in enumerate(NAMES):
    u = User()
    u.idx = i
    u.name = name
    u.major = MAJORS[i // 10]
    u.cohort = COHORT_PATTERN[i % 10]
    if i in NEW:
        u.cohort = 67
    u.cls = f"{u.major} {u.cohort}{'A' if (i % 10) % 2 == 0 else 'B'}"
    u.tier = "power" if i in POWER else "idle" if i in IDLE else "new" if i in NEW else "normal"
    u.status = "INACTIVE" if i == INACTIVE_NEW else "ACTIVE"
    u.visibility = "PUBLIC"
    parts = slug(name).split()
    u.email = f"{parts[-1]}.{''.join(parts[:-1])}@{DOMAIN}"
    u.bio = random.choice(BIOS) if random.random() < 0.6 and u.tier != "idle" else None
    users.append(u)

for i in random.sample([u.idx for u in users if u.tier == "normal"], 6):
    users[i].visibility = "FRIENDS"
users[11].visibility = "PRIVATE"
users[44].visibility = "PRIVATE"

# Sign-up times: a launch wave, then slower growth; the NEW tier is in the last 7 days.
weekly_quota = [15, 9, 6, 5, 4, 3, 2, 2]          # weeks 1..8 (week 8 = days 49-55), then NEW
pool = [u for u in users if u.tier != "new"]
early = [u for u in pool if u.tier == "power" or u.idx in (SPAMMER,)]  # power users join early
rest = [u for u in pool if u not in early]
random.shuffle(rest)
ordered = early + rest
pos = 0
for w, quota in enumerate(weekly_quota):
    for u in ordered[pos:pos + quota]:
        day = w * 7 + random.randrange(7)
        if u.tier == "power":
            day = random.randrange(3)
        if u.idx == SPAMMER:
            day = 30 + random.randrange(5)
        u.created = at_day(day)
    pos += quota
for u in ordered[pos:]:
    u.created = at_day(49 + random.randrange(5))
for u in users:
    if u.tier == "new":
        u.created = at_day(DAYS - 6 + random.randrange(7))
        if u.created > NOW_T:
            u.created = NOW_T - 300
users.sort(key=lambda u: u.created)
for k, u in enumerate(users, start=1):
    u.k = k
by_idx = {u.idx: u for u in users}
active_users = [u for u in users if u.status == "ACTIVE"]

# student codes: 11 + entry year + 4 digits (K64 entered 2022)
used_codes = set()
for u in users:
    while True:
        code = f"11{u.cohort - 42:02d}{random.randint(1000, 9999)}"
        if code not in used_codes:
            used_codes.add(code)
            u.code = code
            break

WEIGHT = {"power": 5.0, "normal": 1.4, "idle": 0.15, "new": 0.6}


def w(u):
    return WEIGHT[u.tier] if u.status == "ACTIVE" else 0


# ---------------------------------------------------------------------------
# Friendships and follows
# ---------------------------------------------------------------------------

def affinity(a, b2):
    s = 1.0
    if a.major == b2.major:
        s += 3
    if a.cohort == b2.cohort:
        s += 2
    if a.cls == b2.cls:
        s += 3
    return s


pairs = []
for i, a in enumerate(active_users):
    for b2 in active_users[i + 1:]:
        pairs.append((a, b2, w(a) * w(b2) * affinity(a, b2)))

friends = {u.k: set() for u in users}
friendships = []   # (sender, receiver, status, created, accepted)
chosen = set()


def pick_pairs(count, recent=False):
    out = []
    candidates = [p for p in pairs if (p[0].k, p[1].k) not in chosen]
    while len(out) < count and candidates:
        a, b2, _ = random.choices(candidates, [p[2] for p in candidates])[0]
        candidates = [p for p in candidates if not (p[0] is a and p[1] is b2)]
        chosen.add((a.k, b2.k))
        out.append((a, b2))
    return out


for a, b2 in pick_pairs(165):
    sender, receiver = (a, b2) if random.random() < 0.5 else (b2, a)
    lo = max(a.created, b2.created)
    created = after(lo, 4 * DAY, clamp=True)
    accepted = after(created, 600, clamp=True)
    friendships.append((sender, receiver, "ACCEPTED", created, accepted))
    friends[a.k].add(b2.k)
    friends[b2.k].add(a.k)

# Pending requests: recent, several aimed at the newest users
pending_pairs = pick_pairs(18)
for u in [x for x in users if x.tier == "new" and x.status == "ACTIVE"]:
    for s in random.sample([x for x in active_users if x.major == u.major and x is not u], 2):
        key = tuple(sorted((s.k, u.k)))
        if key not in chosen and s.k not in friends[u.k]:
            chosen.add(key)
            pending_pairs.append((s, u))
for a, b2 in pending_pairs:
    sender, receiver = (a, b2) if a.created <= b2.created else (b2, a)
    lo = max(a.created, b2.created, (DAYS - 14) * DAY)
    friendships.append((sender, receiver, "PENDING", after(lo, 3 * DAY, clamp=True), None))

follows = []   # (follower, following, created)
follow_set = set()
targets_w = [w(u) ** 1.6 for u in active_users]
while len(follows) < 120:
    f = random.choices(active_users, [w(u) for u in active_users])[0]
    t = random.choices(active_users, targets_w)[0]
    if f is t or (f.k, t.k) in follow_set:
        continue
    follow_set.add((f.k, t.k))
    follows.append((f, t, after(max(f.created, t.created), 6 * DAY, clamp=True)))

# ---------------------------------------------------------------------------
# Study groups
# ---------------------------------------------------------------------------

GROUPS = [
    # name, description, course, major, cohort, privacy, requires_approval, owner idx, size, pending
    ("Ôn thi Cấu trúc dữ liệu và giải thuật", "Cùng nhau giải đề, chia sẻ code mẫu và lý thuyết CTDL&GT trước kỳ thi.",
     "CTDL", "CNTT", 65, "PUBLIC", False, 2, 18, 0),
    ("CLB Lập trình NEU", "Nơi chia sẻ kiến thức lập trình, thông báo hackathon, workshop và cơ hội thực tập.",
     None, None, None, "PUBLIC", False, 12, 20, 0),
    ("Học máy & Phân tích dữ liệu", "Thảo luận bài giảng Học máy, notebook Python, Kaggle và đồ án cuối kỳ.",
     "HM", "KHDL", None, "PUBLIC", True, 31, 14, 2),
    ("Xác suất thống kê - Hỏi đáp", "Hỏi đáp bài tập Xác suất thống kê, chia sẻ đề thi các năm.",
     "XSTK", None, None, "PUBLIC", False, 40, 12, 0),
    ("Nhóm bài tập lớn Phân tích và thiết kế thuật toán", "Nhóm 5 - bài tập lớn quy hoạch động và tham lam. Họp online tối thứ 4.",
     "CNTT1118", "CNTT", 65, "PRIVATE", True, 0, 6, 1),
    ("Cơ sở dữ liệu K65", "Bài tập SQL, chuẩn hoá và thiết kế ERD cho lớp CSDL K65.",
     "CSDL", "HTTTQL", 65, "PRIVATE", True, 25, 10, 2),
    ("Kho đề thi & đáp án các môn", "Bán đề thi và đáp án có sẵn, inbox để mua.",
     None, None, None, "PUBLIC", False, CHEATER, 6, 0),
]


class Group:
    pass


groups = []
for gk, (name, desc, course, major, cohort, privacy, approval, owner_idx, size, pending) in enumerate(GROUPS, 1):
    g = Group()
    g.k, g.name, g.desc, g.course, g.major, g.cohort = gk, name, desc, course, major, cohort
    g.privacy, g.approval = privacy, approval
    g.owner = by_idx[owner_idx]
    g.status = "ACTIVE"
    g.created = after(g.owner.created, 3 * DAY, clamp=True)
    if gk == 7:
        g.created = after(max(g.owner.created, 32 * DAY), DAY, clamp=True)

    def score(u, g=g):
        s = w(u) + 0.3
        if g.major and u.major == g.major:
            s *= 4
        if g.cohort and u.cohort == g.cohort:
            s *= 2
        if g.course and g.course in MAJOR_COURSES[u.major]:
            s *= 2
        return s

    cand = [u for u in active_users if u is not g.owner and u.created < NOW_T - DAY]
    members = []
    while len(members) < size - 1:
        u = random.choices(cand, [score(u) for u in cand])[0]
        cand.remove(u)
        members.append(u)
    g.members = [(g.owner, "OWNER", "JOINED", g.created)]
    for u in members:
        g.members.append((u, "MEMBER", "JOINED", after(max(g.created, u.created), 3 * DAY, clamp=True)))
    for u in random.sample(cand, pending):
        g.members.append((u, "MEMBER", "PENDING", after(max(g.created, u.created, (DAYS - 10) * DAY), DAY, clamp=True)))
    g.joined = {m[0].k: m[3] for m in g.members if m[2] == "JOINED"}
    groups.append(g)

# ---------------------------------------------------------------------------
# Post content
# ---------------------------------------------------------------------------

# (type, text, tags). {c} = course name; templates without {c} get no course.
NORMAL_TPL = [
    ("Mình vừa tổng hợp đề cương ôn tập môn {c}, ai cần thì comment để mình gửi file nhé.", ["Tài liệu", "Ôn thi"]),
    ("Chia sẻ slide bài giảng {c} từ chương 1 đến chương 6, lớp nào cũng tham khảo được.", ["Tài liệu"]),
    ("Kinh nghiệm qua môn {c}: làm hết bài tập trên lớp, xem lại đề các năm trước và đừng bỏ buổi chữa bài nào.", ["Kinh nghiệm học tập", "Ôn thi"]),
    ("Note lại mấy dạng bài hay ra trong đề thi {c}, mọi người bổ sung giúp mình nhé 👇", ["Ôn thi", "Thi cử"]),
    ("Cuối cùng cũng nộp xong báo cáo {c} 🎉 Cảm ơn cả nhóm đã thức mấy đêm liền.", ["Bài tập nhóm"]),
    ("Ai học {c} lớp chiều thứ 3 thì tuần này nghỉ nhé, thầy báo học bù vào thứ 7.", ["Sự kiện"]),
    ("Mình làm mindmap tóm tắt toàn bộ {c}, in ra A3 ôn rất tiện. Link ở comment.", ["Tài liệu", "Ôn thi"]),
    ("Review môn {c}: khối lượng kiến thức vừa phải, quan trọng là chăm làm bài tập về nhà.", ["Kinh nghiệm học tập"]),
    ("Bộ câu hỏi trắc nghiệm {c} 200 câu có đáp án, mình gom từ nhiều nguồn, ai cần lấy nhé.", ["Tài liệu", "Thi cử"]),
    ("Học nhóm {c} tối nay 20h trên Google Meet, ai muốn vào thì để lại comment.", ["Nhóm học tập"]),
    ("Điểm giữa kỳ {c} có rồi đó mọi người, check trên cổng thông tin nhé.", ["Thi cử"]),
    ("Tổng hợp video bài giảng {c} hay trên YouTube, xem lúc ôn thi rất dễ hiểu.", ["Tài liệu"]),
    ("Đồ án {c} của nhóm mình đã lên GitHub, mọi người góp ý giúp với 🙏", ["Đồ án", "Lập trình"]),
    ("Mấy lỗi hay gặp khi làm bài tập {c} mà mình đã từng mắc, chia sẻ để mọi người tránh.", ["Kinh nghiệm học tập"]),
]
NORMAL_FREE = [
    ("Công ty mình đang thực tập tuyển intern Backend Java, ưu tiên K64-K65. Ai quan tâm inbox mình nhé.", ["Thực tập", "Việc làm"]),
    ("Thứ 7 tuần này Trường Công nghệ có workshop \"AI trong tài chính\", đăng ký trên fanpage trường nhé.", ["Sự kiện"]),
    ("Học bổng khuyến khích học tập kỳ này đã có danh sách, mọi người vào cổng sinh viên xem nha.", ["Học bổng"]),
    ("CLB Lập trình tuyển thành viên mới, không yêu cầu kinh nghiệm, chỉ cần nhiệt tình 💪", ["Câu lạc bộ", "Sự kiện"]),
    ("Chia sẻ CV xin thực tập Data Analyst mình đã dùng, đã pass vòng hồ sơ 3 công ty.", ["Thực tập", "Việc làm"]),
    ("Lộ trình tự học Spring Boot cho người mới: Java core → Spring Core → Spring Data JPA → Security → REST API.", ["Lập trình", "Kinh nghiệm học tập"]),
    ("Hackathon NEU 2026 mở đăng ký rồi, giải nhất 30 triệu. Team mình còn thiếu 1 bạn frontend!", ["Sự kiện", "Lập trình"]),
    ("Tips học tiếng Anh chuyên ngành IT: đọc tài liệu chính thức thay vì bài dịch, đỡ sai thuật ngữ hơn.", ["Kinh nghiệm học tập"]),
    ("Thư viện mở cửa đến 21h trong mùa thi, ai cần chỗ ôn bài yên tĩnh thì lên tầng 5 nhé.", ["Thi cử"]),
    ("Chia sẻ template báo cáo thực tập chuẩn format của trường, đỡ mất công căn lề.", ["Thực tập", "Tài liệu"]),
    ("Vừa nhận offer thực tập ở ngân hàng sau 3 vòng phỏng vấn 🥳 Ai cần kinh nghiệm phỏng vấn thì hỏi mình nhé.", ["Thực tập", "Việc làm"]),
    ("Mình tổng hợp 50 câu hỏi phỏng vấn SQL hay gặp kèm lời giải.", ["Cơ sở dữ liệu", "Việc làm"]),
    ("Ai còn đi học ngày mưa thế này thì đúng là chân ái 🌧️", []),
    ("Giới thiệu extension VS Code mình dùng hằng ngày: Prettier, ESLint, GitLens, Error Lens.", ["Lập trình"]),
    ("Kinh nghiệm cân bằng giữa đi làm thêm và học: lên lịch theo tuần và ưu tiên deadline gần.", ["Kinh nghiệm học tập"]),
    ("Đề xuất của Đoàn trường: mở thêm phòng tự học buổi tối ở nhà A2, ai đồng ý thì like nhé.", ["Sự kiện"]),
    ("Chia sẻ bộ dataset bán lẻ để luyện Power BI, có sẵn mô hình dữ liệu dạng star schema.", ["Tài liệu", "Hệ thống thông tin"]),
]
QUESTION_TPL = [
    ("Mọi người ơi, bài tập chương 3 môn {c} câu 5 làm thế nào ạ? Mình ra kết quả khác đáp án.", ["Hỏi đáp", "Bài tập"]),
    ("Có ai biết thi cuối kỳ {c} dạng tự luận hay trắc nghiệm không ạ?", ["Hỏi đáp", "Thi cử"]),
    ("Môn {c} nên đọc giáo trình nào thì dễ hiểu nhất vậy mọi người?", ["Hỏi đáp", "Tài liệu"]),
    ("Xin đề thi {c} các năm trước với ạ, mình cảm ơn nhiều 🙏", ["Hỏi đáp", "Ôn thi"]),
    ("Giữa kỳ {c} có được mang tài liệu vào phòng thi không mọi người?", ["Hỏi đáp", "Thi cử"]),
    ("Có ai học {c} rồi review giúp mình độ khó với ạ, kỳ sau mình định đăng ký.", ["Hỏi đáp"]),
    ("Bài tập lớn {c} nhóm mình chưa có ý tưởng, mọi người gợi ý đề tài với?", ["Hỏi đáp", "Bài tập nhóm"]),
    ("Phần cuối của {c} mình đọc mãi không hiểu, có ai giải thích ngắn gọn giúp không ạ?", ["Hỏi đáp"]),
    ("Học {c} cần nắm chắc kiến thức nền nào trước vậy mọi người?", ["Hỏi đáp", "Kinh nghiệm học tập"]),
]
QUESTION_FREE = [
    ("Spring Boot báo LazyInitializationException khi trả entity ra JSON thì xử lý sao ạ?", ["Hỏi đáp", "Lập trình"]),
    ("Đăng ký học phần kỳ sau mở ngày nào vậy mọi người?", ["Hỏi đáp"]),
    ("Nên học React hay Vue cho người mới bắt đầu frontend ạ?", ["Hỏi đáp", "Lập trình"]),
    ("Có ai biết thủ tục xin bảo lưu kết quả học tập không ạ?", ["Hỏi đáp"]),
    ("PostgreSQL với MySQL thì đi thực tập nên học cái nào hơn mọi người?", ["Hỏi đáp", "Cơ sở dữ liệu"]),
    ("Chứng chỉ tiếng Anh đầu ra của trường mình là IELTS bao nhiêu vậy ạ?", ["Hỏi đáp"]),
    ("Git bị conflict khi merge nhánh, mình lỡ tay xóa code của bạn cùng nhóm, có cách nào lấy lại không? 😭", ["Hỏi đáp", "Lập trình"]),
    ("Năm 2 thì nên đi thực tập sớm hay tập trung kéo GPA trước ạ?", ["Hỏi đáp", "Thực tập"]),
    ("Có ai dùng Docker trên Windows bị lỗi WSL không khởi động được không ạ?", ["Hỏi đáp", "Lập trình"]),
    ("Pandas đọc file CSV tiếng Việt bị lỗi font thì sửa thế nào ạ?", ["Hỏi đáp", "Lập trình"]),
    ("Nộp hồ sơ học bổng doanh nghiệp cần những giấy tờ gì vậy mọi người?", ["Hỏi đáp", "Học bổng"]),
]
SHARE_TEXT = ["Bài này hữu ích nè mọi người", "Lưu lại để ôn thi", "Tag mấy đứa lớp mình vào xem", "Đúng cái mình đang cần 👍",
              "Share cho ai cần", "Mọi người tham khảo nhé", "Hay quá nên share", None, None]

COMMENTS_GENERAL = [
    "Cho mình xin với ạ", "Cảm ơn bạn nhiều!", "Hay quá, lưu lại ôn dần", "Tài liệu xịn thật sự 👍", "Hóng phần tiếp theo",
    "Mình cũng đang cần cái này", "Share đúng lúc quá", "Cho mình xin link với", "Bạn ơi gửi mình qua mail được không?",
    "Chuẩn luôn", "Quá đỉnh 🔥", "Đã lưu, cảm ơn bạn", "Có bản PDF không bạn?", "Like mạnh cho bài này",
    "Cảm ơn, mai thi rồi mới thấy 😅", "Đúng cái mình đang tìm", "Mình đọc xong thấy dễ hiểu hơn hẳn",
    "Xin phép share về nhóm lớp nhé", "Bạn tổng hợp kỹ thật", "Mình bổ sung: nên làm thêm đề năm 2024 nữa",
    "Chúc mừng bạn nha 🎉", "Đi không mọi người ơi?", "Đăng ký rồi nha", "Tuyệt vời, cảm ơn admin",
    "Kỳ trước mình học cũng thấy vậy", "Năm nào cũng có dạng này", "+1, mình xác nhận", "Có ai đi cùng không?",
]
COMMENTS_ANSWER = [
    "Bạn xem lại điều kiện dừng của vòng lặp, mình đoán sai ở đó", "Thi tự luận 60 phút nhé, được mang 1 tờ A4 viết tay",
    "Đọc giáo trình của khoa là đủ, thêm slide thầy là ổn", "Mình gửi đề qua tin nhắn rồi nhé",
    "Bạn thử dùng fetch join hoặc trả DTO thay vì entity xem", "Cổng đăng ký mở sáng thứ 2 tuần sau, nhớ canh 8h",
    "Câu đó phải dùng công thức xác suất đầy đủ, không dùng Bayes được", "Đề tài quản lý ký túc xá hoặc thư viện là dễ làm nhất",
    "Mình học rồi, không khó đâu, chịu khó làm bài tập là qua", "Nên nắm vững đại số tuyến tính trước bạn ạ",
    "Học PostgreSQL đi, giờ nhiều công ty dùng lắm", "git reflog cứu được đó bạn, thử xem",
    "Bạn thêm encoding='utf-8-sig' khi đọc là được", "Đáp án sách bị sai đó, bạn làm đúng rồi",
    "Kỳ trước mình thi trắc nghiệm 40 câu, 50 phút", "Theo mình nên đi thực tập từ hè năm 3",
    "Inbox mình gửi tài liệu nhé", "Phần đó xem video của thầy trên YouTube dễ hiểu hơn",
    "Cập nhật WSL lên bản mới rồi restart là chạy", "Có nha, mình gửi bộ đề 3 năm gần nhất",
    "Bạn vẽ sơ đồ ra giấy trước rồi hãy code", "Chương đó chỉ cần nhớ 3 định lý chính thôi",
]
REPLIES = [
    "Cảm ơn bạn nhiều nha!", "Ok bạn, để mình thử", "Đã gửi qua tin nhắn nhé", "Mình làm được rồi, cảm ơn 🙏",
    "Chuẩn luôn", "Haha đúng vậy", "Mình check mail rồi nhé", "Bạn nói đúng, mình nhầm", "Ý kiến hay đó",
    "Mình cũng nghĩ vậy", "Tối nay mình gửi nhé", "Có gì hỏi tiếp nha", "Nhận được rồi ạ", "👍👍",
]

# ---------------------------------------------------------------------------
# Posts
# ---------------------------------------------------------------------------


class Post:
    pass


posts = []
used_texts = set()


def make_content(u, kind, course=None):
    """kind = NORMAL or QUESTION. Returns (text, course_code, tags)."""
    for _ in range(40):
        if kind == "QUESTION":
            use_course = course is not None or random.random() < 0.6
            tpl = random.choice(QUESTION_TPL if use_course else QUESTION_FREE)
        else:
            use_course = course is not None or random.random() < 0.55
            tpl = random.choice(NORMAL_TPL if use_course else NORMAL_FREE)
        text, tags = tpl
        c = None
        if "{c}" in text:
            c = course or random.choice(MAJOR_COURSES[u.major])
            text = text.format(c=COURSES[c])
        if text not in used_texts or _ > 30:
            used_texts.add(text)
            return text, c, list(tags)
    return text, c, list(tags)


POSTS_PER_TIER = {"power": (17, 24), "normal": (2, 5), "idle": (0, 1), "new": (0, 2)}

for u in active_users:
    lo, hi = POSTS_PER_TIER[u.tier]
    count = random.randint(lo, hi)
    if u.idx == SPAMMER:
        count = 1
    my_groups = [g for g in groups if u.k in g.joined and g.status == "ACTIVE" and g.k != 7]
    for _ in range(count):
        p = Post()
        p.author = u
        p.kind = "QUESTION" if random.random() < 0.35 else "NORMAL"
        p.group = None
        if my_groups and random.random() < 0.3:
            p.group = random.choice(my_groups)
        p.lo = max(u.created, p.group.joined[u.k] if p.group else 0)
        day = ramp_day(p.lo // DAY + 1) if p.lo // DAY < DAYS else DAYS
        p.t = max(at_day(day), p.lo + 30)
        if p.t > NOW_T:
            p.t = random.randint(p.lo + 1, NOW_T)
        p.content, p.course, p.tags = make_content(u, p.kind, p.group.course if p.group else None)
        p.anonymous = bool(p.group and p.kind == "QUESTION" and random.random() < 0.35)
        if p.group:
            p.visibility = "PUBLIC"
        else:
            p.visibility = random.choices(["PUBLIC", "FRIENDS", "ONLY_ME"], [80, 16, 4])[0]
        p.status = "VISIBLE"
        p.original = None
        p.special = None
        posts.append(p)

# A few posts in the group that later gets locked
cheat_group = groups[6]
for text in ["Có đề thi cuối kỳ XSTK kèm đáp án chi tiết, 50k một bộ, inbox nhé.",
             "Full đề + đáp án CTDL&GT các năm, cam kết giống đề thật 90%.",
             "Nhận làm hộ bài tập lớn và đồ án, giá sinh viên."]:
    p = Post()
    p.author = cheat_group.owner if "Nhận" not in text else by_idx[CHEATER]
    p.kind, p.group, p.course, p.tags = "NORMAL", cheat_group, None, ["Tài liệu"]
    p.t = after(cheat_group.created, DAY, clamp=True)
    p.content, p.anonymous, p.visibility, p.status, p.original, p.special = text, False, "PUBLIC", "VISIBLE", None, None
    posts.append(p)


def special_post(u, text, tags, kind="NORMAL", lo_day=None, special=None):
    p = Post()
    p.author, p.kind, p.group, p.course, p.tags = u, kind, None, None, tags
    p.t = at_day(lo_day) if lo_day else after(u.created, 5 * DAY, clamp=True)
    p.t = max(p.t, u.created + 30)
    p.content, p.anonymous, p.visibility, p.status, p.original = text, False, "PUBLIC", "VISIBLE", None
    p.special = special
    posts.append(p)
    return p


spammer = by_idx[SPAMMER]
spam1 = special_post(spammer, "🔥🔥 Bán acc game giá rẻ, nạp thẻ chiết khấu 30%, inbox ngay kẻo hết!!! 🔥🔥", [], special="spam1")
spam2 = special_post(spammer, "Kiếm 500k/ngày chỉ với điện thoại, không cần kinh nghiệm, ib mình hướng dẫn 💸", [], special="spam2")
cheat_post = special_post(by_idx[CHEATER], "Nhận viết thuê tiểu luận, làm hộ bài tập lớn các môn, giá rẻ, bảo mật tuyệt đối.",
                          ["Bài tập"], lo_day=40, special="cheat")
misinfo = special_post(by_idx[33], "Nghe nói kỳ này trường bỏ thi cuối kỳ môn Xác suất thống kê, chỉ tính điểm quá trình, thật không mọi người?",
                       ["Hỏi đáp", "Thi cử"], kind="QUESTION", lo_day=46, special="misinfo")
ielts = special_post(by_idx[27], "Khóa IELTS cấp tốc giảm 50% cho sinh viên NEU, đăng ký qua link trong bio, chỉ còn 10 suất!",
                     [], lo_day=DAYS - 3, special="ielts")

posts.sort(key=lambda p: p.t)

# Shares of popular public posts
shareable = [p for p in posts if p.group is None and p.visibility == "PUBLIC" and p.special is None]
share_posts = []
for _ in range(16):
    orig = random.choice(shareable[: int(len(shareable) * 0.85)])
    sharer = random.choices(active_users, [w(u) for u in active_users])[0]
    if sharer is orig.author:
        continue
    t = after(max(orig.t, sharer.created), 2 * DAY)
    if t is None:
        continue
    p = Post()
    p.author, p.kind, p.group, p.course, p.tags = sharer, "SHARE", None, None, []
    p.t, p.content, p.anonymous = t, random.choice(SHARE_TEXT), False
    p.visibility = random.choices(["PUBLIC", "FRIENDS"], [85, 15])[0]
    p.status, p.original, p.special = "VISIBLE", orig, None
    share_posts.append(p)
posts.extend(share_posts)
posts.sort(key=lambda p: p.t)

# Some posts deleted by their authors
for p in random.sample([p for p in posts if p.special is None and p.kind != "SHARE" and not any(s.original is p for s in share_posts)], 3):
    p.status = "DELETED"

for k, p in enumerate(posts, start=1):
    p.k = k


def can_see(u, p):
    if u.status != "ACTIVE":
        return False
    if p.group is not None:
        return u.k in p.group.joined and p.group.joined[u.k] < NOW_T
    if p.visibility == "PUBLIC":
        return True
    if p.visibility == "FRIENDS":
        return u.k in friends[p.author.k] or u is p.author
    return u is p.author


def interactor_weight(u, p):
    s = w(u)
    if u.k in friends[p.author.k]:
        s *= 3
    if u.major == p.author.major:
        s *= 1.5
    return s


# ---------------------------------------------------------------------------
# Likes, comments, saves
# ---------------------------------------------------------------------------

likes = []        # (post, user, t)
comments = []


class Comment:
    pass


for p in posts:
    if p.visibility == "ONLY_ME" and p.group is None:
        continue
    viewers = [u for u in active_users if u is not p.author and can_see(u, p)]
    if not viewers:
        continue
    pop = random.lognormvariate(1.45, 0.6)
    if p.author.tier == "power":
        pop *= 1.7
    if p.kind == "SHARE":
        pop *= 0.4
    if p.special in ("spam1", "spam2", "cheat", "ielts"):
        pop = random.randint(0, 2)
    age_days = (NOW_T - p.t) / DAY
    if age_days < 2:
        pop *= 0.3 + 0.35 * age_days
    n_likes = min(len(viewers), int(round(pop)))
    pool = list(viewers)
    for _ in range(n_likes):
        u = random.choices(pool, [interactor_weight(x, p) for x in pool])[0]
        pool.remove(u)
        t = after(max(p.t, u.created, p.group.joined.get(u.k, 0) if p.group else 0), 900)
        if t is not None:
            likes.append((p, u, t))

    # comments
    if p.special in ("spam1", "spam2", "ielts", "cheat"):
        n_top = random.randint(0, 1)
    else:
        n_top = int(random.lognormvariate(0.45, 0.6)) + (1 if p.kind == "QUESTION" else 0)
        if p.author.tier == "power":
            n_top += 1
        if p.kind == "SHARE":
            n_top = random.randint(0, 1)
        if age_days < 1:
            n_top = min(n_top, 1)
    top_level = []
    for _ in range(n_top):
        u = random.choices(viewers, [interactor_weight(x, p) for x in viewers])[0]
        t = after(max(p.t, u.created, p.group.joined.get(u.k, 0) if p.group else 0), 600)
        if t is None:
            continue
        c = Comment()
        c.post, c.author, c.parent, c.t = p, u, None, t
        c.content = random.choice(COMMENTS_ANSWER if p.kind == "QUESTION" and random.random() < 0.7 else COMMENTS_GENERAL)
        c.anonymous = bool(p.group and random.random() < 0.12)
        c.status, c.special = "VISIBLE", None
        comments.append(c)
        top_level.append(c)
        # replies: mostly the post author answering
        if random.random() < 0.3:
            for _r in range(random.choice([1, 1, 1, 2])):
                ru = p.author if random.random() < 0.6 else random.choice(viewers + [p.author])
                if ru is c.author or ru.status != "ACTIVE":
                    continue
                rt = after(c.t, 240)
                if rt is None:
                    continue
                r = Comment()
                r.post, r.author, r.parent, r.t = p, ru, c, rt
                r.content = random.choice(REPLIES)
                r.anonymous = bool(p.group and p.anonymous and ru is p.author)
                r.status, r.special = "VISIBLE", None
                comments.append(r)


def special_comment(post, author, text, special, lag=600):
    c = Comment()
    c.post, c.author, c.parent = post, author, None
    c.t = after(max(post.t, author.created), lag, clamp=True)
    c.content, c.anonymous, c.status, c.special = text, False, "VISIBLE", special
    comments.append(c)
    return c


toxic = by_idx[TOXIC]
q_posts = [p for p in posts if p.kind == "QUESTION" and p.group is None and p.visibility == "PUBLIC"
           and p.status == "VISIBLE" and p.special is None and p.author is not toxic]
q_early = [p for p in q_posts if p.t < 45 * DAY]
q_late = [p for p in q_posts if 50 * DAY < p.t < 58 * DAY]
toxic1 = special_comment(random.choice(q_early), toxic, "Câu này dễ thế mà cũng phải lên hỏi à, tự đọc sách đi chứ.", "toxic1")
toxic2 = special_comment(random.choice(q_late), toxic, "Học kiểu này thì trượt môn là cái chắc 🙄", "toxic2")
normal_reported = random.choice([c for c in comments if c.special is None and c.parent is None
                                 and c.post.group is None and 45 * DAY < c.t < 55 * DAY])
spam_cmt = special_comment(random.choice([p for p in posts if p.group is None and p.visibility == "PUBLIC"
                                          and p.status == "VISIBLE" and p.t > 52 * DAY and p.special is None]),
                           by_idx[CHEATER], "Inbox mình nhận viết thuê tiểu luận giá sinh viên, uy tín 100% nhé mọi người!", "spam")

# a few comments deleted by their authors
for c in random.sample([c for c in comments if c.special is None and c.parent is None], 4):
    c.status = "DELETED"

comments.sort(key=lambda c: c.t)
# a reply must come after its parent in id order too
for k, c in enumerate(comments, start=1):
    c.k = k
assert all(c.parent is None or c.parent.k < c.k for c in comments)

saved = []
seen_saves = set()
doc_posts = [p for p in posts if p.status == "VISIBLE" and ("Tài liệu" in p.tags or "Ôn thi" in p.tags)]
while len(saved) < 95:
    p = random.choice(doc_posts if random.random() < 0.75 else posts)
    u = random.choices(active_users, [w(x) for x in active_users])[0]
    if (u.k, p.k) in seen_saves or p.status != "VISIBLE" or not can_see(u, p) or u is p.author:
        continue
    t = after(max(p.t, u.created), DAY)
    if t is None:
        continue
    seen_saves.add((u.k, p.k))
    saved.append((u, p, t))

# ---------------------------------------------------------------------------
# Conversations and messages
# ---------------------------------------------------------------------------

DIRECT_DIALOGS = [
    ["Ê mai học mấy giờ nhỉ?", "7h sáng nhé, phòng 305 A2", "Ok, nhớ mang laptop", "Ừ, mai gặp"],
    ["Bạn ơi làm xong bài tập CTDL chưa?", "Xong câu 1 2 rồi, câu 3 đang bí", "Câu 3 dùng stack là ra đó", "À hiểu rồi, cảm ơn nha 😁"],
    ["Tối nay họp nhóm không?", "Có, 9h tối trên Meet", "Mình gửi link sau nhé", "Ok"],
    ["Gửi mình file slide chương 4 với", "Đây nhé, mình gửi qua drive rồi", "Nhận được rồi, thanks", "👍"],
    ["Nghe nói thứ 6 được nghỉ học à?", "Ừ thầy đi hội thảo", "Tuyệt vời 😆", "Nhưng có bài tập về nhà đấy", "Biết ngay mà"],
    ["Bạn ơi đề tài đồ án nhóm mình chốt chưa?", "Chốt quản lý thư viện nhé", "Ok, để mình vẽ use case trước", "Mình làm phần ERD"],
    ["Đi ăn trưa không?", "Đi, căng tin hay ra ngoài?", "Ra quán bún chả cổng sau đi", "Ok 5 phút nữa xuống"],
    ["Mai thi rồi mà chưa học gì 😭", "Mình cũng thế", "Học nhóm thư viện không?", "Đi, 2h chiều nhé", "Ok"],
    ["Cho mình mượn sách Xác suất thống kê với", "Mai mình mang lên lớp cho", "Cảm ơn bạn nhiều nha"],
    ["Bạn nộp hồ sơ thực tập chưa?", "Nộp rồi, đang chờ phỏng vấn", "Công ty nào thế?", "Fintech ở Cầu Giấy", "Chúc may mắn nhé 🍀", "Cảm ơn 😊"],
    ["Code của bạn chạy được chưa?", "Vẫn lỗi null pointer", "Gửi mình xem đoạn đó", "Đây", "Chưa khởi tạo list kìa", "Trời ơi đúng thật 🤦"],
    ["Có lịch thi chính thức chưa?", "Có rồi, xem trên cổng sinh viên", "Thi CSDL ngày 12 à", "Ừ, ca sáng"],
    ["Bạn có tài liệu Học máy của thầy không?", "Có, để mình gửi", "Cảm ơn nhé, mình bị lỡ buổi đó"],
    ["Cuối tuần đi workshop AI không?", "Đi chứ, đăng ký rồi", "Hẹn gặp ở đó nha"],
    ["Bài thuyết trình mai ai nói phần mở đầu?", "Mình nói cho", "Ok mình làm phần demo", "Nhớ tập trước một lần nhé"],
    ["Ê cái bug hôm qua fix được chưa", "Fix rồi, do sai tên cột trong query", "Ghê thật", "Mất 3 tiếng đấy 😂"],
]
GROUP_DIALOGS = [
    ["Mọi người ơi nhớ deadline nộp báo cáo thứ 6 nhé", "Rõ", "Phần của mình xong rồi", "Mình còn chương 3", "Cố lên mọi người 💪"],
    ["Ai có đề thi năm ngoái không?", "Mình có, gửi lên nhóm nhé", "Cảm ơn bạn", "Đề này khó phết", "Mai học nhóm ôn đề này đi"],
    ["Tối nay họp 9h nha", "Ok", "Mình vào muộn 15p", "Không sao", "Nhớ chuẩn bị phần của mình"],
    ["Thầy vừa thông báo đổi phòng học sang A2-405", "Cảm ơn bạn đã báo", "Ơ mình đang ở A1 rồi 😅", "Chạy sang luôn đi"],
    ["Repo GitHub của nhóm đây nhé, mọi người tạo nhánh riêng rồi làm", "Ok", "Mình push phần login rồi", "Review giúp mình PR với",
     "Đã approve 👍"],
    ["Ai đi hackathon thì điểm danh nhé", "Mình", "Mình nữa", "Cho mình 1 slot", "Đủ 4 người rồi, đăng ký thôi"],
    ["Slide thuyết trình mọi người góp ý giúp", "Màu hơi tối", "Thêm biểu đồ phần kết quả đi", "Ok để mình sửa"],
    ["Có ai hiểu bài hôm nay không 😵", "Không luôn", "Chiều mình giảng lại cho", "Cứu tinh đây rồi 🙏"],
]
REACTIONS = ["👍", "❤️", "😂", "😮", "😢", "🔥"]


class Conv:
    pass


convs = []
messages = []


class Msg:
    pass


def add_session(conv, start, dialog, speakers):
    t = start
    session = []
    for i, line in enumerate(dialog):
        if t > NOW_T:
            break
        m = Msg()
        m.conv, m.sender, m.t = conv, speakers[i % len(speakers)], t
        m.type, m.content, m.post = "TEXT", line, None
        m.reply_to, m.pinned = None, False
        session.append(m)
        t += 1 + int(random.expovariate(1 / 4))
    messages.extend(session)
    return session


accepted = [(a, b2) for (a, b2, s, *_rest) in friendships if s == "ACCEPTED"]
pair_w = [(w(a) + w(b2)) * (2 if a.major == b2.major else 1) for a, b2 in accepted]
direct_pairs = []
while len(direct_pairs) < 22:
    a, b2 = random.choices(accepted, pair_w)[0]
    if (a, b2) not in direct_pairs:
        direct_pairs.append((a, b2))

fs_time = {(f[0].k, f[1].k): f[4] for f in friendships if f[2] == "ACCEPTED"}
fs_time.update({(f[1].k, f[0].k): f[4] for f in friendships if f[2] == "ACCEPTED"})

for a, b2 in direct_pairs:
    c = Conv()
    c.type, c.name, c.members = "DIRECT", None, [a, b2]
    c.admin = None
    lo = fs_time[(a.k, b2.k)]
    sessions = random.randint(1, 4) + (2 if "power" in (a.tier, b2.tier) else 0)
    starts = sorted(daytime(at_day(ramp_day(lo // DAY + 1)) if lo // DAY < DAYS else NOW_T - 120) for _ in range(sessions))
    starts = [max(s, lo + 10) for s in starts]
    for s in starts:
        sp = [a, b2] if random.random() < 0.5 else [b2, a]
        add_session(c, s, random.choice(DIRECT_DIALOGS), sp)
    convs.append(c)

GROUP_CHATS = [
    ("Nhóm 5 - BTL Thuật toán", lambda: [m[0] for m in groups[4].members if m[2] == "JOINED"]),
    ("CNTT 65A 💙", lambda: [u for u in active_users if u.cls == "CNTT 65A" or (u.major == "CNTT" and u.cohort == 65)]),
    ("Team Hackathon NEU", lambda: [by_idx[2], by_idx[12], by_idx[31], by_idx[14]]),
    ("Ôn thi XSTK cấp tốc", lambda: [m[0] for m in groups[3].members if m[2] == "JOINED"][:6]),
    ("KHDL 66 - Học tập", lambda: [u for u in active_users if u.major == "KHDL" and u.cohort in (66, 67)]),
]
for name, members_fn in GROUP_CHATS:
    c = Conv()
    c.type, c.name = "GROUP", name
    c.members = [u for u in members_fn() if u.status == "ACTIVE"]
    c.admin = max(c.members, key=w)
    lo = max(u.created for u in c.members)
    for _ in range(random.randint(4, 7)):
        start = daytime(at_day(ramp_day(lo // DAY + 1))) if lo // DAY < DAYS else NOW_T - 60
        start = max(start, lo + 10)
        dialog = random.choice(GROUP_DIALOGS)
        speakers = random.sample(c.members, min(len(c.members), len(dialog)))
        add_session(c, start, dialog, speakers)
    convs.append(c)

# Some messages share a post; a few replies, pins and reactions
public_visible = [p for p in posts if p.group is None and p.visibility == "PUBLIC" and p.status == "VISIBLE" and p.special is None]
for c in convs:
    for _ in range(random.randint(0, 2)):
        p = random.choice(public_visible)
        sender = random.choice(c.members)
        t = after(max(p.t, *(u.created for u in c.members)), 2 * DAY)
        if t is None:
            continue
        m = Msg()
        m.conv, m.sender, m.t, m.type, m.content, m.post = c, sender, t, "POST", random.choice([None, "Xem bài này đi", "Bài này hay nè"]), p
        m.reply_to, m.pinned = None, False
        messages.append(m)

harass_conv = next(c for c in convs if c.type == "DIRECT")
harass_target = harass_conv.members[1]
m = Msg()
m.conv, m.sender, m.t, m.type = harass_conv, harass_conv.members[0], at_day(DAYS - 2), "TEXT"
m.content = "Hỏi ít thôi, phiền vãi. Tự đi mà làm, đừng có nhắn cho tao nữa."
m.post, m.reply_to, m.pinned = None, None, False
messages.append(m)
harass_msg = m

messages.sort(key=lambda m: m.t)
for k, m in enumerate(messages, start=1):
    m.k = k

by_conv = {}
for m in messages:
    by_conv.setdefault(id(m.conv), []).append(m)
for c in convs:
    ms = by_conv.get(id(c), [])
    c.created = (ms[0].t - 5) if ms else NOW_T - DAY
    c.last = ms[-1].t if ms else None
    c.msgs = ms
    # replies
    for i, m in enumerate(ms[1:], 1):
        if m.type == "TEXT" and random.random() < 0.06:
            m.reply_to = ms[random.randint(max(0, i - 4), i - 1)]
    if c.type == "GROUP" and ms:
        pin = random.choice([m for m in ms if m.type == "TEXT"])
        pin.pinned = True
        pin.pinned_by = c.admin
        pin.pinned_t = after(pin.t, 60, clamp=True)

reactions = []
for m in messages:
    if random.random() < 0.15:
        others = [u for u in m.conv.members if u is not m.sender]
        for u in random.sample(others, min(len(others), random.randint(1, 3))):
            reactions.append((m, u, random.choice(REACTIONS), after(m.t, 30, clamp=True)))

# ---------------------------------------------------------------------------
# Locked group, reports, admin logs
# ---------------------------------------------------------------------------

reports = []


class Report:
    pass


def pick_reporter(exclude):
    while True:
        u = random.choices(active_users, [w(x) + 0.5 for x in active_users])[0]
        if u not in exclude:
            return u


def report(tt, target, owner, reason, desc, status, t, handled=None, note=None, measures=()):
    r = Report()
    r.tt, r.target, r.owner, r.reason, r.desc, r.status = tt, target, owner, reason, desc, status
    used = {x.reporter.k for x in reports if x.target is target}
    while True:
        r.reporter = pick_reporter({owner})
        if r.reporter.k not in used:
            break
    r.t = max(t, r.reporter.created + 10)
    r.handled, r.note, r.measures = handled, note, measures
    reports.append(r)
    return r


def h(t, mean=DAY):
    return after(t, mean, clamp=True)


t1 = after(spam1.t, 300, clamp=True)
r1 = report("POST", spam1, spammer, "SPAM", "Bài quảng cáo bán acc game, không liên quan học tập", "RESOLVED", t1)
r2 = report("POST", spam1, spammer, "SPAM", None, "RESOLVED", after(t1, 200, clamp=True))
r1.handled = r2.handled = h(r2.t, 600)
r1.note = r2.note = "Quảng cáo, spam không liên quan đến học tập"
r1.measures = ("HIDE_CONTENT",)
spam1.status = "HIDDEN"

r3 = report("USER", spammer, spammer, "SPAM", "Tài khoản liên tục đăng quảng cáo", "RESOLVED", after(spam2.t, 400, clamp=True))
r3.handled = h(r3.t, 900)
r3.note = "Tài khoản chuyên đăng spam, tái phạm sau khi đã bị ẩn bài"
r3.measures = ("LOCK_ACCOUNT",)
spammer.status = "LOCKED"

r4 = report("POST", spam2, spammer, "SPAM", "Lừa đảo kiếm tiền online", "PENDING", after(spam2.t, 600, clamp=True))

r5 = report("COMMENT", toxic1, toxic, "HARASSMENT", "Bình luận chế giễu người hỏi bài", "RESOLVED", after(toxic1.t, 240, clamp=True))
r5.handled = h(r5.t)
r5.note = "Bình luận thiếu tôn trọng người khác"
r5.measures = ("HIDE_CONTENT", "WARN_USER")
toxic1.status = "HIDDEN"
r6 = report("COMMENT", toxic2, toxic, "HARASSMENT", "Lại là tài khoản này, nói chuyện rất khó nghe", "PENDING", after(toxic2.t, 300, clamp=True))

r7 = report("POST", cheat_post, by_idx[CHEATER], "ACADEMIC_DISHONESTY", "Nhận làm bài hộ, vi phạm quy chế học tập", "RESOLVED",
            after(cheat_post.t, 500, clamp=True))
r7.handled = h(r7.t)
r7.note = "Quảng cáo dịch vụ làm bài hộ, vi phạm liêm chính học thuật"
r7.measures = ("HIDE_CONTENT", "WARN_USER")
cheat_post.status = "HIDDEN"

r8 = report("GROUP", cheat_group, cheat_group.owner, "ACADEMIC_DISHONESTY", "Nhóm bán đề thi và đáp án", "RESOLVED",
            after(cheat_group.created + 3 * DAY, 2 * DAY, clamp=True))
r9 = report("GROUP", cheat_group, cheat_group.owner, "ACADEMIC_DISHONESTY", None, "RESOLVED", after(r8.t, DAY, clamp=True))
r8.handled = r9.handled = h(r9.t, 400)
r8.note = r9.note = "Nhóm mua bán đề thi, vi phạm quy chế thi"
r8.measures = ("LOCK_GROUP",)
cheat_group.status = "LOCKED"

r10 = report("POST", misinfo, misinfo.author, "MISINFORMATION", "Thông tin sai, trường không có thông báo này", "REJECTED",
             after(misinfo.t, 300, clamp=True))
r10.handled, r10.note = h(r10.t), "Bài viết là câu hỏi xác minh thông tin, không vi phạm"
q_target = random.choice([p for p in q_posts if 40 * DAY < p.t < 55 * DAY and p.status == "VISIBLE"])
r11 = report("POST", q_target, q_target.author, "SPAM", "Câu hỏi này đăng nhiều lần rồi", "REJECTED", after(q_target.t, 600, clamp=True))
r11.handled, r11.note = h(r11.t), "Không phát hiện vi phạm"
r12 = report("COMMENT", normal_reported, normal_reported.author, "INAPPROPRIATE", None, "REJECTED",
             after(normal_reported.t, 600, clamp=True))
r12.handled, r12.note = h(r12.t), "Bình luận bình thường, không vi phạm"

report("MESSAGE", harass_msg, harass_msg.sender, "HARASSMENT", "Bị nhắn tin xúc phạm", "PENDING", after(harass_msg.t, 60, clamp=True))
reports[-1].reporter = harass_target
report("POST", ielts, ielts.author, "SPAM", "Quảng cáo khóa học", "PENDING", after(ielts.t, 300, clamp=True))
report("POST", ielts, ielts.author, "SPAM", None, "PENDING", after(ielts.t, 900, clamp=True))
fake = by_idx[44]
report("USER", fake, fake, "OTHER", "Nghi tài khoản mạo danh, ảnh đại diện và tên giống một bạn lớp mình", "PENDING", at_day(DAYS - 4))
report("COMMENT", spam_cmt, spam_cmt.author, "SPAM", "Quảng cáo viết thuê tiểu luận", "PENDING", after(spam_cmt.t, 120, clamp=True))

for r in reports:
    if r.handled and r.handled > NOW_T:
        r.handled = NOW_T
reports.sort(key=lambda r: r.t)
for k, r in enumerate(reports, start=1):
    r.k = k

# admin logs: one per measure plus RESOLVE_REPORT / REJECT_REPORT, in the order the app writes them
admin_logs = []    # (action, target_type, target_kind, target_key, report, note, t)
handled = sorted([r for r in reports if r.status != "PENDING" and (r.measures or r.status == "REJECTED")], key=lambda r: r.handled)
for r in handled:
    t = r.handled
    if r.status == "REJECTED":
        admin_logs.append(("REJECT_REPORT", "REPORT", "rep", r.k, r, r.note, t))
        continue
    for measure in r.measures:
        if measure == "HIDE_CONTENT":
            if r.tt == "POST":
                admin_logs.append(("HIDE_POST", "POST", "post", r.target.k, r, r.note, t))
            else:
                admin_logs.append(("HIDE_COMMENT", "COMMENT", "cmt", r.target.k, r, r.note, t))
        elif measure == "WARN_USER":
            admin_logs.append(("WARN_USER", "USER", "acc", r.owner.k, r, r.note, t))
        elif measure == "LOCK_ACCOUNT":
            admin_logs.append(("LOCK_ACCOUNT", "USER", "acc", r.owner.k, r, r.note, t))
        elif measure == "LOCK_GROUP":
            admin_logs.append(("LOCK_GROUP", "GROUP", "grp", r.target.k, r, r.note, t))
    admin_logs.append(("RESOLVE_REPORT", "REPORT", "rep", r.k, r, r.note, t))

# ---------------------------------------------------------------------------
# Notifications
# ---------------------------------------------------------------------------

notifications = []   # (recipient, actor or None, type, target_type, target_kind, target_key, content, t)


def notify(recipient, actor, ntype, ttype, tkind, tkey, action, t):
    if actor is not None and actor is recipient:
        return
    # Only the action, like NotificationService: the client puts the actor's name in front of it
    notifications.append((recipient, actor, ntype, ttype, tkind, tkey, action[:500], t))


def preview(s):
    if not s:
        return "[Ảnh]"
    return s if len(s) <= 50 else s[:50] + "…"


for f in friendships:
    sender, receiver, status, created, acc = f
    if status == "PENDING":
        notify(receiver, sender, "FRIEND_REQUEST", "USER", "acc", sender.k, "đã gửi cho bạn lời mời kết bạn", created)
    else:
        notify(sender, receiver, "FRIEND_ACCEPTED", "USER", "acc", receiver.k, "đã chấp nhận lời mời kết bạn của bạn", acc)
for f, t_, at in follows:
    notify(t_, f, "FOLLOW", "USER", "acc", f.k, "đã bắt đầu theo dõi bạn", at)
for p, u, t in likes:
    notify(p.author, u, "LIKE", "POST", "post", p.k, "đã thích bài viết của bạn", t)
for c in comments:
    p = c.post

    def cnotify(recipient, ntype, action, c=c, p=p):
        if recipient is c.author:
            return
        if c.anonymous:
            notify(recipient, None, ntype, "POST", "post", p.k, "Một thành viên ẩn danh " + action, c.t)
        else:
            notify(recipient, c.author, ntype, "POST", "post", p.k, action, c.t)

    if c.parent is not None:
        cnotify(c.parent.author, "REPLY", "đã trả lời bình luận của bạn: " + preview(c.content))
    if c.parent is None or c.parent.author is not p.author:
        cnotify(p.author, "COMMENT", "đã bình luận về bài viết của bạn: " + preview(c.content))
for p in share_posts:
    notify(p.original.author, p.author, "SHARE", "POST", "post", p.original.k, "đã chia sẻ bài viết của bạn", p.t)
for g in groups:
    if g.approval:
        for u, role, status, t in g.members:
            if role == "OWNER":
                continue
            if status == "PENDING":
                notify(g.owner, u, "GROUP", "GROUP", "grp", g.k, f"muốn tham gia nhóm \"{g.name}\"", t)
            else:
                notify(u, g.owner, "GROUP", "GROUP", "grp", g.k, f"đã duyệt yêu cầu tham gia nhóm \"{g.name}\" của bạn", t)

LABELS = {"POST": "một bài viết", "COMMENT": "một bình luận", "GROUP": "một nhóm", "USER": "một tài khoản", "MESSAGE": "một tin nhắn"}
for r in reports:
    if r.status == "PENDING":
        continue
    if r.status == "REJECTED":
        # still viewable, so the notification opens the post (a comment opens its post)
        tk = ("POST", "post", r.target.post.k if r.tt == "COMMENT" else r.target.k)
        notify(r.reporter, None, "REPORT_RESULT", tk[0], tk[1], tk[2],
               f"Báo cáo của bạn về {LABELS[r.tt]} đã được xem xét: chưa phát hiện vi phạm.", r.handled)
    else:
        # content was hidden / locked, so the notification points at the report itself
        notify(r.reporter, None, "REPORT_RESULT", "REPORT", "rep", r.k,
               f"Báo cáo của bạn về {LABELS[r.tt]} đã được xử lý: nội dung vi phạm đã bị xử lý theo quy định.", r.handled)
for action, ttype, tkind, tkey, r, note, t in admin_logs:
    if action == "WARN_USER":
        notify(r.owner, None, "WARNING", "USER", "acc", r.owner.k, "Cảnh cáo từ quản trị viên: " + note, t)
    elif action == "HIDE_POST":
        notify(r.owner, None, "WARNING", "POST", "post", tkey, "Bài viết của bạn đã bị ẩn do vi phạm quy định. Lý do: " + note, t)
    elif action == "HIDE_COMMENT":
        notify(r.owner, None, "WARNING", "POST", "post", r.target.post.k,
               "Bình luận của bạn đã bị ẩn do vi phạm quy định. Lý do: " + note, t)
    elif action == "LOCK_GROUP":
        notify(r.owner, None, "WARNING", "GROUP", "grp", tkey,
               f"Nhóm \"{cheat_group.name}\" đã bị khóa do vi phạm quy định. Lý do: " + note, t)

notifications = [x for x in notifications if x[0].status != "INACTIVE" and x[7] <= NOW_T]
notifications.sort(key=lambda x: x[7])

# ---------------------------------------------------------------------------
# Search history
# ---------------------------------------------------------------------------

KEYWORDS = ["ctdl", "đề thi xstk", "spring boot", "học máy", "thực tập", "tài liệu csdl", "react", "học bổng",
            "đồ án cnpm", "python pandas", "toán cao cấp", "sql join", "clb lập trình", "power bi", "hackathon",
            "lịch thi", "ielts", "docker", "git", "kinh nghiệm phỏng vấn"]
searches = []
for u in active_users:
    for _ in range(random.randint(0, 6) if u.tier != "idle" else random.randint(0, 1)):
        kw = random.choice(KEYWORDS + [random.choice(users).name])
        t = after(u.created, 10 * DAY)
        if t is not None:
            searches.append((u, kw, t))
searches.sort(key=lambda s: s[2])

# ---------------------------------------------------------------------------
# SQL output
# ---------------------------------------------------------------------------

out = []
emit = out.append

emit(f"""-- =====================================================================
-- Demo data for the NEU social network. GENERATED by generate_demo_data.py, do not edit by hand.
--
-- {len(users)} students (@{DOMAIN}, password {PASSWORD}), {len(posts)} posts, {len(comments)} comments,
-- {len(likes)} likes, {len(friendships)} friendships + {len(follows)} follows, {len(groups)} study groups,
-- {len(messages)} messages in {len(convs)} conversations, {len(reports)} reports, over the last {DAYS} days.
--
-- Re-runnable: it deletes the previous demo accounts and everything attached to them first,
-- and all timestamps are relative to the moment it runs.
--
--   docker exec -i neu-social-db psql -U neu -d neu_social -v ON_ERROR_STOP=1 < demo_data.sql
--
-- The backend must have started once before (Flyway tables + the admin account).
-- =====================================================================

BEGIN;

-- The app writes LocalDateTime in Vietnam time; keep the demo data on the same clock.
SET LOCAL TIME ZONE 'Asia/Ho_Chi_Minh';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM accounts WHERE role = 'ADMIN') THEN
        RAISE EXCEPTION 'No admin account yet: start the backend once, then run this script again';
    END IF;
END $$;

-- ---------------------------------------------------------------------
-- 1. Remove the previous demo data
-- ---------------------------------------------------------------------
CREATE TEMP TABLE d_acc ON COMMIT DROP AS SELECT id FROM accounts WHERE email LIKE '%@{DOMAIN}';
CREATE TEMP TABLE d_grp ON COMMIT DROP AS SELECT id FROM study_groups WHERE created_by IN (SELECT id FROM d_acc);
CREATE TEMP TABLE d_post ON COMMIT DROP AS
    SELECT id FROM posts WHERE author_id IN (SELECT id FROM d_acc) OR group_id IN (SELECT id FROM d_grp);
INSERT INTO d_post SELECT id FROM posts
    WHERE original_post_id IN (SELECT id FROM d_post) AND id NOT IN (SELECT id FROM d_post);
CREATE TEMP TABLE d_cmt ON COMMIT DROP AS
    WITH RECURSIVE c AS (
        SELECT id FROM comments WHERE author_id IN (SELECT id FROM d_acc) OR post_id IN (SELECT id FROM d_post)
        UNION SELECT x.id FROM comments x JOIN c ON x.parent_id = c.id)
    SELECT id FROM c;
CREATE TEMP TABLE d_conv ON COMMIT DROP AS
    SELECT DISTINCT conversation_id AS id FROM conversation_members WHERE account_id IN (SELECT id FROM d_acc);
CREATE TEMP TABLE d_msg ON COMMIT DROP AS
    SELECT id FROM messages WHERE conversation_id IN (SELECT id FROM d_conv)
        OR sender_id IN (SELECT id FROM d_acc) OR post_id IN (SELECT id FROM d_post);
CREATE TEMP TABLE d_rep ON COMMIT DROP AS
    SELECT id FROM reports WHERE reporter_id IN (SELECT id FROM d_acc)
        OR (target_type = 'USER'    AND target_id IN (SELECT id FROM d_acc))
        OR (target_type = 'POST'    AND target_id IN (SELECT id FROM d_post))
        OR (target_type = 'COMMENT' AND target_id IN (SELECT id FROM d_cmt))
        OR (target_type = 'GROUP'   AND target_id IN (SELECT id FROM d_grp))
        OR (target_type = 'MESSAGE' AND target_id IN (SELECT id FROM d_msg));

DELETE FROM admin_logs WHERE report_id IN (SELECT id FROM d_rep)
    OR (target_type = 'REPORT'  AND target_id IN (SELECT id FROM d_rep))
    OR (target_type = 'USER'    AND target_id IN (SELECT id FROM d_acc))
    OR (target_type = 'POST'    AND target_id IN (SELECT id FROM d_post))
    OR (target_type = 'COMMENT' AND target_id IN (SELECT id FROM d_cmt))
    OR (target_type = 'GROUP'   AND target_id IN (SELECT id FROM d_grp));
DELETE FROM notifications WHERE actor_id IN (SELECT id FROM d_acc)
    OR (target_type = 'POST'   AND target_id IN (SELECT id FROM d_post))
    OR (target_type = 'GROUP'  AND target_id IN (SELECT id FROM d_grp))
    OR (target_type = 'USER'   AND target_id IN (SELECT id FROM d_acc))
    OR (target_type = 'REPORT' AND target_id IN (SELECT id FROM d_rep));
DELETE FROM reports WHERE id IN (SELECT id FROM d_rep);
DELETE FROM messages WHERE id IN (SELECT id FROM d_msg);
DELETE FROM conversations WHERE id IN (SELECT id FROM d_conv);
DELETE FROM comments WHERE id IN (SELECT id FROM d_cmt);
DELETE FROM posts WHERE id IN (SELECT id FROM d_post) AND original_post_id IS NOT NULL;
DELETE FROM posts WHERE id IN (SELECT id FROM d_post);
DELETE FROM study_groups WHERE id IN (SELECT id FROM d_grp);
DELETE FROM files WHERE uploader_id IN (SELECT id FROM d_acc);
DELETE FROM accounts WHERE id IN (SELECT id FROM d_acc);   -- profiles, likes, friendships, ... cascade

-- ---------------------------------------------------------------------
-- 2. Helpers: generator time -> timestamp, and generator keys -> real ids
-- ---------------------------------------------------------------------
-- t = day * 1440 + minute, day 0 = {DAYS} days ago, day {DAYS} = today (scaled into the part of today
-- that has already passed, so nothing lies in the future).
CREATE FUNCTION pg_temp.ts(t int) RETURNS timestamp LANGUAGE sql AS $$
    SELECT CASE WHEN t >= {DAYS * DAY}
        THEN date_trunc('day', LOCALTIMESTAMP)
             + (LOCALTIMESTAMP - date_trunc('day', LOCALTIMESTAMP)) * ((t - {DAYS * DAY}) / {DAY}.0)
        ELSE date_trunc('day', LOCALTIMESTAMP) - INTERVAL '{DAYS} days' + t * INTERVAL '1 minute'
    END
$$;

-- Ids are taken from each table's sequence in key order, so ids grow with time like real data.
CREATE TEMP TABLE m (kind text, k int, id bigint, PRIMARY KEY (kind, k)) ON COMMIT DROP;
INSERT INTO m SELECT 'acc',  k, nextval(pg_get_serial_sequence('accounts', 'id'))      FROM generate_series(1, {len(users)}) k;
INSERT INTO m SELECT 'grp',  k, nextval(pg_get_serial_sequence('study_groups', 'id'))  FROM generate_series(1, {len(groups)}) k;
INSERT INTO m SELECT 'post', k, nextval(pg_get_serial_sequence('posts', 'id'))         FROM generate_series(1, {len(posts)}) k;
INSERT INTO m SELECT 'cmt',  k, nextval(pg_get_serial_sequence('comments', 'id'))      FROM generate_series(1, {len(comments)}) k;
INSERT INTO m SELECT 'conv', k, nextval(pg_get_serial_sequence('conversations', 'id')) FROM generate_series(1, {len(convs)}) k;
INSERT INTO m SELECT 'msg',  k, nextval(pg_get_serial_sequence('messages', 'id'))      FROM generate_series(1, {len(messages)}) k;
INSERT INTO m SELECT 'rep',  k, nextval(pg_get_serial_sequence('reports', 'id'))       FROM generate_series(1, {len(reports)}) k;
""")

# accounts + profiles
emit("-- ---------------------------------------------------------------------\n-- 3. Accounts and profiles\n"
     "-- ---------------------------------------------------------------------")
rows = []
for u in users:
    rows.append([str(u.k), q(u.email), q(u.status), str(u.created), q(u.name), q(u.code), q(u.bio), q(u.major),
                 q(u.cls), str(u.cohort), q(u.visibility)])
emit(f"""CREATE TEMP TABLE v_user ON COMMIT DROP AS SELECT * FROM (VALUES
{values(rows)}
) v(k, email, status, t, full_name, student_code, bio, major, class_name, cohort, visibility);

INSERT INTO accounts (id, email, password_hash, role, status, created_at, updated_at)
SELECT m.id, v.email, {q(PASSWORD_HASH)}, 'USER', v.status, pg_temp.ts(v.t), NULL
FROM v_user v JOIN m ON m.kind = 'acc' AND m.k = v.k;

INSERT INTO profiles (account_id, full_name, student_code, avatar_url, bio, major_id, class_name, cohort, visibility, updated_at)
SELECT m.id, v.full_name, v.student_code, NULL, v.bio, mj.id, v.class_name, v.cohort, v.visibility, pg_temp.ts(v.t)
FROM v_user v JOIN m ON m.kind = 'acc' AND m.k = v.k JOIN majors mj ON mj.code = v.major;
""")

# friendships, follows
rows = [[str(s.k), str(r.k), q(st), str(c), n(a)] for s, r, st, c, a in friendships]
emit(f"""-- 4. Friendships and follows
INSERT INTO friendships (sender_id, receiver_id, status, created_at, accepted_at)
SELECT s.id, r.id, v.status, pg_temp.ts(v.t), CASE WHEN v.ta IS NULL THEN NULL ELSE pg_temp.ts(v.ta) END
FROM (VALUES
{values(rows)}
) v(s, r, status, t, ta)
JOIN m s ON s.kind = 'acc' AND s.k = v.s JOIN m r ON r.kind = 'acc' AND r.k = v.r;
""")
rows = [[str(f.k), str(t_.k), str(t)] for f, t_, t in follows]
emit(f"""INSERT INTO follows (follower_id, following_id, created_at)
SELECT a.id, b.id, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(a, b, t)
JOIN m a ON a.kind = 'acc' AND a.k = v.a JOIN m b ON b.kind = 'acc' AND b.k = v.b;
""")

# groups
rows = [[str(g.k), q(g.name), q(g.desc), q(g.course), q(g.major), n(g.cohort), q(g.privacy), b(g.approval),
         q(g.status), str(g.owner.k), str(g.created)] for g in groups]
emit(f"""-- 5. Study groups
INSERT INTO study_groups (id, name, description, avatar_url, course_id, major_id, cohort, privacy, requires_approval,
                          status, created_by, created_at)
SELECT g.id, v.name, v.description, NULL, c.id, mj.id, v.cohort, v.privacy, v.approval, v.status, o.id, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(k, name, description, course, major, cohort, privacy, approval, status, owner, t)
JOIN m g ON g.kind = 'grp' AND g.k = v.k JOIN m o ON o.kind = 'acc' AND o.k = v.owner
LEFT JOIN courses c ON c.code = v.course LEFT JOIN majors mj ON mj.code = v.major;
""")
rows = [[str(g.k), str(u.k), q(role), q(st), str(t)] for g in groups for u, role, st, t in g.members]
emit(f"""INSERT INTO group_members (group_id, account_id, role, status, joined_at)
SELECT g.id, a.id, v.role, v.status, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(g, a, role, status, t)
JOIN m g ON g.kind = 'grp' AND g.k = v.g JOIN m a ON a.kind = 'acc' AND a.k = v.a;
""")

# posts
rows = []
for p in posts:
    rows.append([str(p.k), str(p.author.k), q(p.course) + ("::text" if p.k == 1 else ""), n(p.group.k if p.group else None),
                 n(p.original.k if p.original else None), q(p.kind if p.kind != "SHARE" else "SHARE"), q(p.content),
                 q(p.visibility), q(p.status), b(p.anonymous), str(p.t)])
emit(f"""-- 6. Posts and tags
INSERT INTO posts (id, author_id, course_id, group_id, original_post_id, post_type, content, visibility, status,
                   is_anonymous, created_at, updated_at)
SELECT p.id, a.id, c.id, g.id, o.id, v.type, v.content, v.visibility, v.status, v.anon, pg_temp.ts(v.t), NULL
FROM (VALUES
{values(rows)}
) v(k, author, course, grp, orig, type, content, visibility, status, anon, t)
JOIN m p ON p.kind = 'post' AND p.k = v.k JOIN m a ON a.kind = 'acc' AND a.k = v.author
LEFT JOIN courses c ON c.code = v.course
LEFT JOIN m g ON g.kind = 'grp' AND g.k = v.grp
LEFT JOIN m o ON o.kind = 'post' AND o.k = v.orig
ORDER BY v.k;
""")
rows = [[str(p.k), q(tag)] for p in posts for tag in dict.fromkeys(p.tags)]
emit(f"""INSERT INTO post_tags (post_id, tag_id)
SELECT p.id, t.id
FROM (VALUES
{values(rows)}
) v(p, tag)
JOIN m p ON p.kind = 'post' AND p.k = v.p JOIN tags t ON t.name = v.tag;
""")

# comments
rows = [[str(c.k), str(c.post.k), str(c.author.k), n(c.parent.k if c.parent else None), q(c.content), q(c.status),
         b(c.anonymous), str(c.t)] for c in comments]
emit(f"""-- 7. Comments, likes, saved posts
INSERT INTO comments (id, post_id, author_id, parent_id, content, status, is_anonymous, created_at, updated_at)
SELECT c.id, p.id, a.id, pr.id, v.content, v.status, v.anon, pg_temp.ts(v.t), NULL
FROM (VALUES
{values(rows)}
) v(k, post, author, parent, content, status, anon, t)
JOIN m c ON c.kind = 'cmt' AND c.k = v.k JOIN m p ON p.kind = 'post' AND p.k = v.post
JOIN m a ON a.kind = 'acc' AND a.k = v.author LEFT JOIN m pr ON pr.kind = 'cmt' AND pr.k = v.parent
ORDER BY v.k;
""")
rows = [[str(p.k), str(u.k), str(t)] for p, u, t in likes]
emit(f"""INSERT INTO post_likes (post_id, account_id, created_at)
SELECT p.id, a.id, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(p, a, t)
JOIN m p ON p.kind = 'post' AND p.k = v.p JOIN m a ON a.kind = 'acc' AND a.k = v.a;
""")
rows = [[str(u.k), str(p.k), str(t)] for u, p, t in saved]
emit(f"""INSERT INTO saved_posts (account_id, post_id, created_at)
SELECT a.id, p.id, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(a, p, t)
JOIN m a ON a.kind = 'acc' AND a.k = v.a JOIN m p ON p.kind = 'post' AND p.k = v.p;
""")

# conversations
rows = []
for ck, c in enumerate(convs, start=1):
    c.k = ck
    u1 = c.members[0].k if c.type == "DIRECT" else None
    u2 = c.members[1].k if c.type == "DIRECT" else None
    rows.append([str(c.k), q(c.type), q(c.name), n(u1), n(u2), str(c.created), n(c.last)])
emit(f"""-- 8. Conversations and messages
INSERT INTO conversations (id, type, direct_key, name, avatar_url, created_at, last_message_at)
SELECT c.id, v.type,
       CASE WHEN v.type = 'DIRECT' THEN LEAST(a.id, b.id) || '_' || GREATEST(a.id, b.id) END,
       v.name, NULL, pg_temp.ts(v.t), CASE WHEN v.tl IS NULL THEN NULL ELSE pg_temp.ts(v.tl) END
FROM (VALUES
{values(rows)}
) v(k, type, name, u1, u2, t, tl)
JOIN m c ON c.kind = 'conv' AND c.k = v.k
LEFT JOIN m a ON a.kind = 'acc' AND a.k = v.u1 LEFT JOIN m b ON b.kind = 'acc' AND b.k = v.u2;
""")
rows = []
for c in convs:
    for u in c.members:
        role = "ADMIN" if c.type == "GROUP" and u is c.admin else "MEMBER"
        # who has read what: most members are up to date, some have unread messages
        last_read = c.last
        if c.msgs and random.random() < 0.3:
            others = [m for m in c.msgs if m.sender is not u]
            if others:
                last_read = others[max(0, len(others) - random.randint(1, 4))].t - 1
        rows.append([str(c.k), str(u.k), q(role), n(last_read), b(c.type == "GROUP" and random.random() < 0.1),
                     str(c.created)])
emit(f"""INSERT INTO conversation_members (conversation_id, account_id, role, last_read_at, is_muted, joined_at)
SELECT c.id, a.id, v.role, CASE WHEN v.tr IS NULL THEN NULL ELSE pg_temp.ts(v.tr) END, v.muted, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(c, a, role, tr, muted, t)
JOIN m c ON c.kind = 'conv' AND c.k = v.c JOIN m a ON a.kind = 'acc' AND a.k = v.a;
""")
rows = []
for msg in messages:
    rows.append([str(msg.k), str(msg.conv.k), str(msg.sender.k), n(msg.post.k if msg.post else None), q(msg.type),
                 q(msg.content) + ("::text" if msg.k == 1 else ""), n(msg.reply_to.k if msg.reply_to else None),
                 n(msg.pinned_t if msg.pinned else None), n(msg.pinned_by.k if msg.pinned else None), str(msg.t)])
emit(f"""INSERT INTO messages (id, conversation_id, sender_id, file_id, post_id, message_type, content, created_at,
                      reply_to_id, is_forwarded, recalled_at, pinned_at, pinned_by)
SELECT msg.id, c.id, s.id, NULL, p.id, v.type, v.content, pg_temp.ts(v.t), r.id, FALSE, NULL,
       CASE WHEN v.tp IS NULL THEN NULL ELSE pg_temp.ts(v.tp) END, pb.id
FROM (VALUES
{values(rows)}
) v(k, conv, sender, post, type, content, reply_to, tp, pinned_by, t)
JOIN m msg ON msg.kind = 'msg' AND msg.k = v.k JOIN m c ON c.kind = 'conv' AND c.k = v.conv
JOIN m s ON s.kind = 'acc' AND s.k = v.sender
LEFT JOIN m p ON p.kind = 'post' AND p.k = v.post
LEFT JOIN m r ON r.kind = 'msg' AND r.k = v.reply_to
LEFT JOIN m pb ON pb.kind = 'acc' AND pb.k = v.pinned_by
ORDER BY v.k;
""")
rows = [[str(msg.k), str(u.k), q(e), str(t)] for msg, u, e, t in reactions]
emit(f"""INSERT INTO message_reactions (message_id, account_id, emoji, created_at)
SELECT msg.id, a.id, v.emoji, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(msg, a, emoji, t)
JOIN m msg ON msg.kind = 'msg' AND msg.k = v.msg JOIN m a ON a.kind = 'acc' AND a.k = v.a;
""")

# reports
KIND = {"POST": "post", "COMMENT": "cmt", "USER": "acc", "GROUP": "grp", "MESSAGE": "msg"}
rows = []
for r in reports:
    rows.append([str(r.k), str(r.reporter.k), q(r.tt), q(KIND[r.tt]), str(r.target.k), q(r.reason), q(r.desc),
                 q(r.status), q(r.note), str(r.t), n(r.handled if r.status != "PENDING" else None)])
emit(f"""-- 9. Reports and admin logs (handled by the first admin account)
INSERT INTO reports (id, reporter_id, target_type, target_id, reason, description, status, handler_id, note,
                     created_at, handled_at)
SELECT r.id, a.id, v.tt, t.id, v.reason, v.description, v.status,
       CASE WHEN v.status <> 'PENDING' THEN (SELECT id FROM accounts WHERE role = 'ADMIN' ORDER BY id LIMIT 1) END,
       v.note, pg_temp.ts(v.t), CASE WHEN v.th IS NULL THEN NULL ELSE pg_temp.ts(v.th) END
FROM (VALUES
{values(rows)}
) v(k, reporter, tt, tkind, tk, reason, description, status, note, t, th)
JOIN m r ON r.kind = 'rep' AND r.k = v.k JOIN m a ON a.kind = 'acc' AND a.k = v.reporter
JOIN m t ON t.kind = v.tkind AND t.k = v.tk
ORDER BY v.k;
""")
rows = [[q(a), q(tt), q(tkind), str(tk), str(r.k), q(note), str(t)] for a, tt, tkind, tk, r, note, t in admin_logs]
emit(f"""INSERT INTO admin_logs (admin_id, action, target_type, target_id, report_id, note, created_at)
SELECT (SELECT id FROM accounts WHERE role = 'ADMIN' ORDER BY id LIMIT 1), v.action, v.tt, t.id, r.id, v.note, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(action, tt, tkind, tk, rep, note, t)
JOIN m t ON t.kind = v.tkind AND t.k = v.tk JOIN m r ON r.kind = 'rep' AND r.k = v.rep
ORDER BY v.t;
""")

# notifications
rows = []
for rec, actor, ntype, ttype, tkind, tkey, content, t in notifications:
    age = NOW_T - t
    is_read = age > 3 * DAY or (age > 12 * 60 and random.random() < 0.6)
    rows.append([str(rec.k), n(actor.k if actor else None), q(ntype), q(ttype), q(tkind), str(tkey), q(content), b(is_read), str(t)])
emit(f"""-- 10. Notifications
INSERT INTO notifications (recipient_id, actor_id, type, target_type, target_id, content, is_read, created_at)
SELECT r.id, a.id, v.type, v.tt, t.id, v.content, v.is_read, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(rec, actor, type, tt, tkind, tk, content, is_read, t)
JOIN m r ON r.kind = 'acc' AND r.k = v.rec LEFT JOIN m a ON a.kind = 'acc' AND a.k = v.actor
JOIN m t ON t.kind = v.tkind AND t.k = v.tk
ORDER BY v.t;
""")

rows = [[str(u.k), q(kw), str(t)] for u, kw, t in searches]
emit(f"""-- 11. Search history
INSERT INTO search_histories (account_id, keyword, created_at)
SELECT a.id, v.keyword, pg_temp.ts(v.t)
FROM (VALUES
{values(rows)}
) v(a, keyword, t)
JOIN m a ON a.kind = 'acc' AND a.k = v.a
ORDER BY v.t;

COMMIT;
""")

target = Path(__file__).with_name("demo_data.sql")
target.write_text("\n".join(out), encoding="utf-8", newline="\n")

# ---------------------------------------------------------------------------
# Summary (also a sanity check against the target ranges)
# ---------------------------------------------------------------------------
def week_counts(times):
    c = [0] * 9
    for t in times:
        c[min(8, t // (7 * DAY))] += 1
    return c


print(f"wrote {target}")
print(f"users {len(users)}  posts {len(posts)}  comments {len(comments)}  likes {len(likes)}  saves {len(saved)}")
print(f"friendships {len(friendships)} ({sum(1 for f in friendships if f[2] == 'ACCEPTED')} accepted)  follows {len(follows)}")
print(f"groups {len(groups)} sizes {[sum(1 for m in g.members if m[2] == 'JOINED') for g in groups]}")
print(f"conversations {len(convs)}  messages {len(messages)}  reactions {len(reactions)}")
print(f"reports {len(reports)} {dict((s, sum(1 for r in reports if r.status == s)) for s in ('PENDING', 'RESOLVED', 'REJECTED'))}")
print(f"notifications {len(notifications)}  searches {len(searches)}  admin logs {len(admin_logs)}")
print("new users / week ", week_counts([u.created for u in users]))
print("posts / week     ", week_counts([p.t for p in posts]))
print("per major ", {mj: sum(1 for u in users if u.major == mj) for mj in MAJORS})
print("per cohort", {c: sum(1 for u in users if u.cohort == c) for c in (64, 65, 66, 67)})
top = sorted(users, key=lambda u: -sum(1 for p in posts if p.author is u))[:6]
print("top posters", [(u.name, sum(1 for p in posts if p.author is u)) for u in top])
print("power users", [u.email for u in users if u.tier == "power"])
