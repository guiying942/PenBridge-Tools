# -*- coding: utf-8 -*-
"""Add global pen haptic texture selector to com.x1y9.probe MainActivity."""
import io
import os

APK_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'apk')
SMALI_DIR = os.path.join(APK_DIR, 'smali', 'com', 'x1y9', 'app')

KEYS = ['follow', 'fountain', 'ball', 'brush', 'highlight', 'pencil', 'eraser']
LABELS = ['跟随应用', '钢笔', '圆珠笔', '画笔', '荧光笔', '铅笔', '橡皮擦']
TITLE = '全局手写笔震动纹理'
CANCEL = '取消'


def esc(s):
    return s.encode('unicode_escape').decode('ascii')


def array_init(reg, items, len_reg, tmp, idx):
    lines = ['    const/4 %s, 0x7' % len_reg,
             '    new-array %s, %s, [Ljava/lang/String;' % (reg, len_reg)]
    for i, v in enumerate(items):
        lines += ['    const-string %s, "%s"' % (tmp, esc(v)),
                  '    const/4 %s, 0x%x' % (idx, i),
                  '    aput-object %s, %s, %s' % (tmp, reg, idx)]
    return '\n'.join(lines)


s4 = '''.class Lcom/x1y9/app/MainActivity$4;
.super Ljava/lang/Object;

# interfaces
.implements Landroid/view/View$OnClickListener;


# instance fields
.field final synthetic this$0:Lcom/x1y9/app/MainActivity;

.field final synthetic val$value:Landroid/widget/TextView;


# direct methods
.method constructor <init>(Lcom/x1y9/app/MainActivity;Landroid/widget/TextView;)V
    .locals 0

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    iput-object p1, p0, Lcom/x1y9/app/MainActivity$4;->this$0:Lcom/x1y9/app/MainActivity;
    iput-object p2, p0, Lcom/x1y9/app/MainActivity$4;->val$value:Landroid/widget/TextView;

    return-void
.end method


# virtual methods
.method public onClick(Landroid/view/View;)V
    .locals 2

    iget-object v0, p0, Lcom/x1y9/app/MainActivity$4;->this$0:Lcom/x1y9/app/MainActivity;
    iget-object v1, p0, Lcom/x1y9/app/MainActivity$4;->val$value:Landroid/widget/TextView;
    invoke-virtual {v0, v1}, Lcom/x1y9/app/MainActivity;->pickHapticTexture(Landroid/widget/TextView;)V

    return-void
.end method
'''
io.open(os.path.join(SMALI_DIR, 'MainActivity$4.smali'), 'w', encoding='utf-8', newline='\n').write(s4)

s5 = '''.class Lcom/x1y9/app/MainActivity$5;
.super Ljava/lang/Object;

# interfaces
.implements Landroid/content/DialogInterface$OnClickListener;


# instance fields
.field final synthetic this$0:Lcom/x1y9/app/MainActivity;

.field final synthetic val$value:Landroid/widget/TextView;


# direct methods
.method constructor <init>(Lcom/x1y9/app/MainActivity;Landroid/widget/TextView;)V
    .locals 0

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    iput-object p1, p0, Lcom/x1y9/app/MainActivity$5;->this$0:Lcom/x1y9/app/MainActivity;
    iput-object p2, p0, Lcom/x1y9/app/MainActivity$5;->val$value:Landroid/widget/TextView;

    return-void
.end method


# virtual methods
.method public onClick(Landroid/content/DialogInterface;I)V
    .locals 6

''' + array_init('v0', KEYS, 'v3', 'v4', 'v5') + '''
    aget-object v0, v0, p2

''' + array_init('v1', LABELS, 'v3', 'v4', 'v5') + '''
    aget-object v1, v1, p2

    iget-object v2, p0, Lcom/x1y9/app/MainActivity$5;->this$0:Lcom/x1y9/app/MainActivity;
    invoke-static {v2}, Lcom/x1y9/app/MainActivity;->-$$Nest$fgetprefs(Lcom/x1y9/app/MainActivity;)Landroid/content/SharedPreferences;
    move-result-object v2

    invoke-interface {v2}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;
    move-result-object v2

    const-string v3, "global_haptic_texture"
    invoke-interface {v2, v3, v0}, Landroid/content/SharedPreferences$Editor;->putString(Ljava/lang/String;Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;
    move-result-object v2

    invoke-interface {v2}, Landroid/content/SharedPreferences$Editor;->apply()V

    iget-object v2, p0, Lcom/x1y9/app/MainActivity$5;->val$value:Landroid/widget/TextView;
    invoke-virtual {v2, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    invoke-interface {p1}, Landroid/content/DialogInterface;->dismiss()V

    return-void
.end method
'''
io.open(os.path.join(SMALI_DIR, 'MainActivity$5.smali'), 'w', encoding='utf-8', newline='\n').write(s5)

main_p = os.path.join(SMALI_DIR, 'MainActivity.smali')
main = io.open(main_p, 'r', encoding='utf-8').read()
anchor = '''    .line 175
    invoke-virtual {v10, v0}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V
'''
assert main.count(anchor) == 1, 'anchor not unique'
main = main.replace(anchor, anchor + '''
    .line 176
    move-object/from16 v0, p0
    invoke-direct {v0, v10}, Lcom/x1y9/app/MainActivity;->addHapticTextureRow(Landroid/widget/LinearLayout;)V
''')

methods = '''
.method private addHapticTextureRow(Landroid/widget/LinearLayout;)V
    .locals 7

    new-instance v0, Landroid/widget/TextView;
    invoke-direct {v0, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    const/high16 v1, 0x41500000    # 13.0f
    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setTextSize(F)V

    const v1, -0x73736d
    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setTextColor(I)V

    invoke-static {p0}, Lcom/x1y9/app/MainActivity;->-$$Nest$fgetprefs(Lcom/x1y9/app/MainActivity;)Landroid/content/SharedPreferences;
    move-result-object v1

    const-string v2, "global_haptic_texture"
    const-string v3, "follow"
    invoke-interface {v1, v2, v3}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v1

''' + array_init('v2', KEYS, 'v3', 'v5', 'v6') + '''
    invoke-static {v2}, Ljava/util/Arrays;->asList([Ljava/lang/Object;)Ljava/util/List;
    move-result-object v2

    invoke-interface {v2, v1}, Ljava/util/List;->indexOf(Ljava/lang/Object;)I
    move-result v1

    if-ltz v1, :cond_0

''' + array_init('v4', LABELS, 'v3', 'v5', 'v6') + '''
    aget-object v5, v4, v1
    goto :goto_0

    :cond_0
    const-string v5, "''' + esc('跟随应用') + '''"

    :goto_0
    invoke-virtual {v0, v5}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const-string v1, "''' + esc(TITLE) + '''"
    invoke-direct {p0, v1, v0}, Lcom/x1y9/app/MainActivity;->row(Ljava/lang/String;Landroid/view/View;)Landroid/widget/LinearLayout;
    move-result-object v1

    new-instance v2, Lcom/x1y9/app/MainActivity$4;
    invoke-direct {v2, p0, v0}, Lcom/x1y9/app/MainActivity$4;-><init>(Lcom/x1y9/app/MainActivity;Landroid/widget/TextView;)V
    invoke-virtual {v1, v2}, Landroid/widget/LinearLayout;->setOnClickListener(Landroid/view/View$OnClickListener;)V

    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    invoke-direct {p0}, Lcom/x1y9/app/MainActivity;->divider()Landroid/view/View;
    move-result-object v1
    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    return-void
.end method

.method public pickHapticTexture(Landroid/widget/TextView;)V
    .locals 7

    new-instance v0, Landroid/app/AlertDialog$Builder;
    invoke-direct {v0, p0}, Landroid/app/AlertDialog$Builder;-><init>(Landroid/content/Context;)V

    const-string v1, "''' + esc(TITLE) + '''"
    invoke-virtual {v0, v1}, Landroid/app/AlertDialog$Builder;->setTitle(Ljava/lang/CharSequence;)Landroid/app/AlertDialog$Builder;
    move-result-object v0

''' + array_init('v2', LABELS, 'v3', 'v5', 'v6') + '''
''' + array_init('v4', KEYS, 'v3', 'v5', 'v6') + '''
    invoke-static {p0}, Lcom/x1y9/app/MainActivity;->-$$Nest$fgetprefs(Lcom/x1y9/app/MainActivity;)Landroid/content/SharedPreferences;
    move-result-object v5

    const-string v3, "global_haptic_texture"
    const-string v1, "follow"
    invoke-interface {v5, v3, v1}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    move-result-object v5

    invoke-static {v4}, Ljava/util/Arrays;->asList([Ljava/lang/Object;)Ljava/util/List;
    move-result-object v4

    invoke-interface {v4, v5}, Ljava/util/List;->indexOf(Ljava/lang/Object;)I
    move-result v1

    new-instance v3, Lcom/x1y9/app/MainActivity$5;
    invoke-direct {v3, p0, p1}, Lcom/x1y9/app/MainActivity$5;-><init>(Lcom/x1y9/app/MainActivity;Landroid/widget/TextView;)V

    invoke-virtual {v0, v2, v1, v3}, Landroid/app/AlertDialog$Builder;->setSingleChoiceItems([Ljava/lang/CharSequence;ILandroid/content/DialogInterface$OnClickListener;)Landroid/app/AlertDialog$Builder;
    move-result-object v0

    const-string v1, "''' + esc(CANCEL) + '''"
    const/4 v2, 0x0
    invoke-virtual {v0, v1, v2}, Landroid/app/AlertDialog$Builder;->setNegativeButton(Ljava/lang/CharSequence;Landroid/content/DialogInterface$OnClickListener;)Landroid/app/AlertDialog$Builder;
    move-result-object v0

    invoke-virtual {v0}, Landroid/app/AlertDialog$Builder;->show()Landroid/app/AlertDialog;

    return-void
.end method
'''
main = main.rstrip() + '\n' + methods
io.open(main_p, 'w', encoding='utf-8', newline='\n').write(main)
print('patch_app.py: smali generated')
