from PIL import Image, ImageDraw, ImageFont, ImageFilter
import glob, os, sys
S = os.environ.get('SHOTS', '/tmp/shots/')
FONT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'res', 'font') + '/'
OUT = sys.argv[1]
BG = (243, 239, 230); INK = (28, 52, 42); SUB = (140, 106, 43)

def crop(path):
    # Tour shots are found by name (tour/ar-*-plan-new-span.jpg): their numbers move as the tour grows.
    found = sorted(glob.glob(S + path))
    if len(found) != 1:
        sys.exit(f'{path}: {len(found)} shots match')
    return Image.open(found[0]).convert('RGB').crop((0, 110, 1080, 2360))

def looks():
    parts = [crop(p) for p in ('09-look-1-sepia.png', '09-look-2-night.png', '09-look-4-eink.png')]
    out = parts[0].copy(); w = out.width // 3
    for i, p in enumerate(parts):
        out.paste(p.crop((i * w, 0, (i + 1) * w if i < 2 else out.width, out.height)), (i * w, 0))
    return out

def frame(shot, title, sub, lang):
    canvas = Image.new('RGB', (1080, 1920), BG)
    d = ImageDraw.Draw(canvas)
    tf = ImageFont.truetype(FONT + 'amiri_bold.ttf', 78 if lang == 'ar' else 70)
    sf = ImageFont.truetype(FONT + 'amiri_regular.ttf', 44 if lang == 'ar' else 42)
    kw = dict(direction='rtl', language='ar') if lang == 'ar' else {}
    if sub:
        d.text((540, 120), title, font=tf, fill=INK, anchor='mm', **kw)
        d.text((540, 225), sub, font=sf, fill=SUB, anchor='mm', **kw)
    else:  # a title alone sits in the middle of the band above the shot
        d.text((540, 160), title, font=tf, fill=INK, anchor='mm', **kw)
    top, bottom = 300, 1870
    h = bottom - top; w = round(shot.width * h / shot.height)
    shot = shot.resize((w, h), Image.LANCZOS)
    x = (1080 - w) // 2
    r = 44
    shadow = Image.new('L', (1080, 1920), 0)
    ImageDraw.Draw(shadow).rounded_rectangle((x, top + 14, x + w, bottom + 14), r, fill=70)
    shadow = shadow.filter(ImageFilter.GaussianBlur(26))
    canvas.paste(Image.new('RGB', canvas.size, (120, 100, 70)), (0, 0), shadow)
    mask = Image.new('L', (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), r, fill=255)
    canvas.paste(shot, (x, top), mask)
    ImageDraw.Draw(canvas).rounded_rectangle((x, top, x + w - 1, bottom - 1), r, outline=(214, 204, 186), width=2)
    return canvas

def side(path):
    # A shot of the phone on its side (the journey's, by file name): whole, nothing cropped.
    found = sorted(glob.glob(S + path))
    if len(found) != 1:
        sys.exit(f'{path}: {len(found)} shots match')
    return Image.open(found[0]).convert('RGB')

def frame_side(shot, title, sub, lang):
    # Landscape, as the phone is held (polish, 13 Dec 2026: slot 8, larger words on its side).
    canvas = Image.new('RGB', (1920, 1080), BG)
    d = ImageDraw.Draw(canvas)
    tf = ImageFont.truetype(FONT + 'amiri_bold.ttf', 70 if lang == 'ar' else 64)
    sf = ImageFont.truetype(FONT + 'amiri_regular.ttf', 42 if lang == 'ar' else 40)
    kw = dict(direction='rtl', language='ar') if lang == 'ar' else {}
    d.text((960, 90), title, font=tf, fill=INK, anchor='mm', **kw)
    if sub:
        d.text((960, 180), sub, font=sf, fill=SUB, anchor='mm', **kw)
    top, bottom = 250, 1030
    h = bottom - top; w = round(shot.width * h / shot.height)
    shot = shot.resize((w, h), Image.LANCZOS)
    x = (1920 - w) // 2
    r = 40
    shadow = Image.new('L', canvas.size, 0)
    ImageDraw.Draw(shadow).rounded_rectangle((x, top + 14, x + w, bottom + 14), r, fill=70)
    shadow = shadow.filter(ImageFilter.GaussianBlur(26))
    canvas.paste(Image.new('RGB', canvas.size, (120, 100, 70)), (0, 0), shadow)
    mask = Image.new('L', (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), r, fill=255)
    canvas.paste(shot, (x, top), mask)
    ImageDraw.Draw(canvas).rounded_rectangle((x, top, x + w - 1, bottom - 1), r, outline=(214, 204, 186), width=2)
    return canvas

# Slots 7 and 8 (polish, 13 Dec 2026): missed days, then larger words on the phone's side. The
# page on its side is the same in both languages (the Mushaf's furniture is always Arabic).
SIDE = 'SIDE:17a-text130-ar-6-sideways-large.png'

SETS = {
    'ar': [
        ('tour/ar-*-home-reading.jpg', 'وِردك على مدار يومك', 'في الأوقات التي تختارها'),
        ('tour/ar-*-first-read-page-1.jpg', 'مصحف المدينة كما هو مطبوع', 'صفحةً بصفحة، وسطرًا بسطر'),
        ('tour/ar-*-reader-quarter-ends.jpg', 'أرباعًا أم صفحات؟ الخيار لك', ''),
        ('tour/ar-*-plan-new-span.jpg', 'ختمة أو أكثر في الوقت الذي تختاره', 'ختمتان هذا الشهر، أو أكثر'),
        ('LOOKS', 'قراءة مريحة للعين', 'بنّي دافئ، وليلي، وحبر إلكتروني'),
        ('tour/ar-*-letter-reopened.jpg', 'رسالة مختومة عند كل ختمة', 'وسجلّ لختماتك التامّة'),
        ('tour/ar-*-home-gap.jpg', 'فاتتك أيام؟ لا بأس', 'نوزّع ما فاتك على الأيام الباقية، أو نؤخّر موعد الختم'),
        (SIDE, 'كلمات أكبر', 'في الوضع الأفقي تملأ الصفحةُ عرض الشاشة'),
    ],
    'en': [
        ('tour/en-*-home-reading.jpg', 'Your portion, through the day', 'At the times you choose'),
        ('tour/en-*-first-read-page-1.jpg', 'The Madinah Mushaf, as printed', 'Page for page, line for line'),
        ('tour/en-*-reader-quarter-ends.jpg', 'Quarters or pages: you choose', ''),
        ('tour/en-*-plan-new-span.jpg', 'One Khatma or more, by your date', 'Two this month, or more'),
        ('LOOKS', 'Easy on the eyes', 'Sepia, night and E-Ink'),
        ('tour/en-*-letter-reopened.jpg', 'A sealed letter for every Khatma', 'And a record of every Khatma completed'),
        ('tour/en-*-home-gap.jpg', 'Missed a few days? That\'s all right', 'Spread them over the days left, or move the date'),
        (SIDE, 'Larger words', 'Turn your phone: one page fills the width'),
    ],
}
for lang, items in SETS.items():
    for i, (src, t, s) in enumerate(items, 1):
        if src.startswith('SIDE:'):
            frame_side(side(src[5:]), t, s, lang).save(f'{OUT}/{lang}/{i:02d}.png')
            continue
        shot = looks() if src == 'LOOKS' else crop(src)
        frame(shot, t, s, lang).save(f'{OUT}/{lang}/{i:02d}.png')
