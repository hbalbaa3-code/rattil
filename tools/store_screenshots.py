from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os, sys
S = os.environ.get('SHOTS', '/tmp/shots/')
FONT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'res', 'font') + '/'
OUT = sys.argv[1]
BG = (243, 239, 230); INK = (28, 52, 42); SUB = (140, 106, 43)

def crop(path):
    return Image.open(S + path).convert('RGB').crop((0, 110, 1080, 2360))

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

SETS = {
    'ar': [
        ('tour/ar-45-home-reading.jpg', 'وِردك على مدار يومك', 'في الأوقات التي تختارها'),
        ('tour/ar-04-first-read-page-1.jpg', 'مصحف المدينة كما هو مطبوع', 'صفحةً بصفحة، وسطرًا بسطر'),
        ('tour/ar-132-reader-quarter-ends.jpg', 'أرباعًا أم صفحات؟ الخيار لك', ''),
        ('tour/ar-41-plan-new-span.jpg', 'ختمة أو أكثر في الوقت الذي تختاره', 'ختمتان هذا الشهر، أو أكثر'),
        ('LOOKS', 'قراءة مريحة للعين', 'بنّي دافئ، وليلي، وحبر إلكتروني'),
        ('tour/ar-151-letter-reopened.jpg', 'رسالة مختومة عند كل ختمة', 'وسجلّ لختماتك التامّة'),
    ],
    'en': [
        ('tour/en-45-home-reading.jpg', 'Your portion, through the day', 'At the times you choose'),
        ('tour/en-04-first-read-page-1.jpg', 'The Madinah Mushaf, as printed', 'Page for page, line for line'),
        ('tour/en-132-reader-quarter-ends.jpg', 'Quarters or pages: you choose', ''),
        ('tour/en-41-plan-new-span.jpg', 'One Khatma or more, by your date', 'Two this month, or more'),
        ('LOOKS', 'Easy on the eyes', 'Sepia, night and E-Ink'),
        ('tour/en-151-letter-reopened.jpg', 'A sealed letter for every Khatma', 'And a record of every Khatma completed'),
    ],
}
for lang, items in SETS.items():
    for i, (src, t, s) in enumerate(items, 1):
        shot = looks() if src == 'LOOKS' else crop(src)
        frame(shot, t, s, lang).save(f'{OUT}/{lang}/{i:02d}.png')
