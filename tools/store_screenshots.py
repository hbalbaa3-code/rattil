from PIL import Image, ImageDraw, ImageFont, ImageFilter
import sys
S = '/tmp/shots/'
FONT = '/home/claude/rattil-public/app/src/main/res/font/'
OUT = sys.argv[1]
BG = (243, 239, 230); INK = (28, 52, 42); SUB = (140, 106, 43)

def crop(path):
    return Image.open(S + path).convert('RGB').crop((0, 110, 1080, 2360))

def looks():
    parts = [crop(p) for p in ('09-look-0-paper.png', '09-look-1-sepia.png', '09-look-2-night.png')]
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
    d.text((540, 120), title, font=tf, fill=INK, anchor='mm', **kw)
    d.text((540, 225), sub, font=sf, fill=SUB, anchor='mm', **kw)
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
        ('tour/ar-30-home-reading.jpg', 'وِردك على مدار يومك', 'جلسة بعد كل صلاة تختارها'),
        ('10-an-nisa.png', 'مصحف المدينة كما هو مطبوع', 'صفحةً بصفحة، وسطرًا بسطر'),
        ('tour/ar-07-intro-finish-pages.jpg', 'اختر كيف تختم', 'في شهر، أو في تاريخ تختاره، أو صفحات كل يوم'),
        ('tour/ar-100-card-streak.jpg', 'أهداف صغيرة تعينك على المداومة', 'بطاقة هادئة عند كل جلسة وجزء'),
        ('LOOKS', 'قراءة مريحة للعين', 'مظاهر ورقية وليلية، وحبر إلكتروني'),
        ('tour/ar-108-letter-reopened.jpg', 'رسالة مختومة عند كل ختمة', 'وسجلّ لختماتك التامّة'),
    ],
    'en': [
        ('tour/en-70-home-paper.jpg', 'Your portion, through the day', 'A sitting after each prayer you choose'),
        ('10-an-nisa.png', 'The Madinah Mushaf, as printed', 'Page for page, line for line'),
        ('tour/en-07-intro-finish-pages.jpg', 'Choose how you finish', 'In a month, by a date, or pages a day'),
        ('tour/en-100-card-streak.jpg', 'Small goals to keep you going', "A quiet card for each sitting and juz'"),
        ('LOOKS', 'Easy on the eyes', 'Paper, sepia and night looks, and E-Ink'),
        ('tour/en-108-letter-reopened.jpg', 'A sealed letter for every Khatma', 'And a record of every Khatma completed'),
    ],
}
for lang, items in SETS.items():
    for i, (src, t, s) in enumerate(items, 1):
        shot = looks() if src == 'LOOKS' else crop(src)
        frame(shot, t, s, lang).save(f'{OUT}/{lang}/{i:02d}.png')
