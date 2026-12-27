package com.x1y9.app;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.view.animation.DecelerateInterpolator;

/** HyperOS-style top-right pen battery pill shown when the pen is attached to the magnetic charger. */
public final class BatteryPopup {
    private final Context ctx;
    private final WindowManager wm;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final PillView view;
    private final WindowManager.LayoutParams lp;
    private boolean added;
    private final Runnable hideTask=new Runnable(){ @Override public void run(){ hide(); } };

    public BatteryPopup(Context c){
        ctx=c;
        wm=(WindowManager)c.getSystemService(Context.WINDOW_SERVICE);
        view=new PillView(c);
        // 216x74dp window = 200x58dp pill + 8dp side / 6dp top / 10dp bottom transparent margin
        // so the soft drop shadow is fully contained inside the view bounds (no clipped halo).
        lp=new WindowManager.LayoutParams(dp(216),dp(74),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.END;
        lp.x=dp(392); lp.y=dp(38);
    }
    public boolean isShowing(){ return added; }
    public void show(int level,boolean charging){
        h.removeCallbacks(hideTask);
        view.setData(level,charging);
        if(!added){
            try{ wm.addView(view,lp); added=true; }
            catch(Throwable t){ added=false; return; }
            view.setAlpha(0f); view.setTranslationY(-dp(10));
            view.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
        }else{
            view.setAlpha(1f); view.setTranslationY(0f);
        }
        h.postDelayed(hideTask,3200);
    }
    public void update(int level,boolean charging){ if(added){ view.setData(level,charging); view.invalidate(); } }
    public void hide(){
        if(!added)return;
        h.removeCallbacks(hideTask);
        view.animate().alpha(0f).translationY(-dp(8)).setDuration(200).withEndAction(new Runnable(){
            @Override public void run(){
                try{ wm.removeViewImmediate(view); }catch(Throwable t){}
                added=false;
            }
        }).start();
    }
    public void dismiss(){ h.removeCallbacks(hideTask); hide(); }
    private int dp(float v){ return (int)(v*ctx.getResources().getDisplayMetrics().density+0.5f); }
    private float sp(float v){ return v*ctx.getResources().getDisplayMetrics().scaledDensity; }

    private final class PillView extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private int level=-1; private boolean charging;
        PillView(Context c){ super(c); setLayerType(LAYER_TYPE_SOFTWARE,null); }
        void setData(int l,boolean ch){ level=(l<0?-1:Math.max(0,Math.min(100,l))); charging=ch; invalidate(); }
        @Override protected void onDraw(Canvas canvas){
            float w=getWidth(), hgt=getHeight();
            float padL=dp(8), padT=dp(6), padR=dp(8), padB=dp(10);
            float left=padL, right=w-padR;
            RectF bg=new RectF(left,padT,right,hgt-padB);
            float cy=bg.centerY(), rad=bg.height()/2f;
            // card (shadow fully inside view padding)
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setShadowLayer(dp(6),0,dp(2),0x26000000);
            p.setColor(0xF7FFFFFF);
            canvas.drawRoundRect(bg,rad,rad,p);
            p.clearShadowLayer();
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1)); p.setColor(0x16000000);
            canvas.drawRoundRect(bg,rad,rad,p);
            // icon circle with soft gradient
            float ix=left+dp(29), ir=dp(18);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(ix-ir,cy-ir,ix+ir,cy+ir,0xFFF0F7FF,0xFFD5E7FF,Shader.TileMode.CLAMP));
            canvas.drawCircle(ix,cy,ir,p);
            p.setShader(null);
            drawStylus(canvas,ix,cy);
            // title
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF8A8A8E);
            p.setTextSize(sp(11)); p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
            p.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("手写笔",left+dp(55),cy-dp(4),p);
            // percentage
            p.setColor(0xFF1C1C1E); p.setTextSize(sp(18)); p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
            int shown=level<0?0:level;
            canvas.drawText(level<0?"--%":(level+"%"),left+dp(55),cy+dp(15),p);
            // battery icon
            float bx=right-dp(33);
            RectF body=new RectF(bx-dp(13),cy-dp(7),bx+dp(12),cy+dp(7));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.6f));
            int col=(level>=0&&level<=20)?0xFFFF453A:(charging?0xFF34C759:0xFF1C1C1E);
            p.setColor(col);
            canvas.drawRoundRect(body,dp(4),dp(4),p);
            // terminal
            p.setStyle(Paint.Style.FILL); p.setColor(col);
            canvas.drawRoundRect(new RectF(bx+dp(13),cy-dp(3),bx+dp(15.5f),cy+dp(3)),dp(1),dp(1),p);
            // fill
            float innerW=(body.width()-dp(4))*shown/100f;
            if(innerW>0){
                RectF fill=new RectF(body.left+dp(2),body.top+dp(2),body.left+dp(2)+innerW,body.bottom-dp(2));
                canvas.drawRoundRect(fill,dp(2),dp(2),p);
            }
            if(charging){
                // white bolt overlay
                p.setColor(0xFFFFFFFF);
                Path bolt=new Path();
                bolt.moveTo(bx+dp(1),cy-dp(6));
                bolt.lineTo(bx-dp(4),cy+dp(1));
                bolt.lineTo(bx-dp(0.3f),cy+dp(1));
                bolt.lineTo(bx-dp(1.5f),cy+dp(6));
                bolt.lineTo(bx+dp(4),cy-dp(1));
                bolt.lineTo(bx+dp(0.3f),cy-dp(1));
                bolt.close();
                canvas.drawPath(bolt,p);
            }
        }
        // Realistic (skeuomorphic) Lenovo-style stylus: metallic barrel, grip, side button, cone nib.
        private void drawStylus(Canvas canvas,float ix,float cy){
            // soft shadow in screen space
            canvas.save(); canvas.translate(ix,cy+dp(2.2f)); canvas.rotate(-45f);
            p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0x24000000);
            canvas.drawRoundRect(new RectF(-dp(10.5f),-dp(2.3f),dp(12.2f),dp(2.3f)),dp(2.3f),dp(2.3f),p);
            canvas.restore();
            canvas.save(); canvas.translate(ix,cy); canvas.rotate(-45f);
            // barrel
            RectF body=new RectF(-dp(7.5f),-dp(2.6f),dp(10.5f),dp(2.6f));
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0,-dp(2.6f),0,dp(2.6f),
                    new int[]{0xFFF7F9FB,0xFFDEE3EA,0xFFAEB7C3,0xFF7E8895},
                    new float[]{0f,0.32f,0.68f,1f},Shader.TileMode.CLAMP));
            canvas.drawRoundRect(body,dp(2.4f),dp(2.4f),p);
            p.setShader(null);
            // tail cap
            p.setColor(0xFF3A3F47);
            canvas.drawRoundRect(new RectF(dp(9.3f),-dp(2.45f),dp(13.1f),dp(2.45f)),dp(2.2f),dp(2.2f),p);
            // blue accent ring
            p.setColor(0xFF3482FF);
            canvas.drawRect(new RectF(dp(8.1f),-dp(2.55f),dp(9.15f),dp(2.55f)),p);
            // grip ring
            p.setColor(0xFF8791A0);
            canvas.drawRect(new RectF(-dp(7.6f),-dp(2.55f),-dp(6.6f),dp(2.55f)),p);
            // cone / nib section
            Path cone=new Path();
            cone.moveTo(-dp(13.6f),0);
            cone.lineTo(-dp(7.2f),-dp(2.5f));
            cone.lineTo(-dp(7.2f),dp(2.5f));
            cone.close();
            p.setShader(new LinearGradient(0,-dp(2.5f),0,dp(2.5f),
                    new int[]{0xFFF5F7FA,0xFFCBD2DB,0xFF8B94A2},
                    new float[]{0f,0.5f,1f},Shader.TileMode.CLAMP));
            canvas.drawPath(cone,p);
            p.setShader(null);
            // dark tip
            p.setColor(0xFF3A3F47);
            Path tip=new Path();
            tip.moveTo(-dp(14.5f),0);
            tip.lineTo(-dp(13.0f),-dp(0.95f));
            tip.lineTo(-dp(13.0f),dp(0.95f));
            tip.close();
            canvas.drawPath(tip,p);
            // side button
            p.setColor(0xFF4D5664);
            canvas.drawRoundRect(new RectF(-dp(4.4f),-dp(1.25f),dp(0.8f),dp(0.35f)),dp(0.8f),dp(0.8f),p);
            // glossy highlight
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(0.8f)); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0x99FFFFFF);
            canvas.drawLine(-dp(5.6f),-dp(1.55f),dp(7.4f),-dp(1.55f),p);
            // subtle outline for definition
            p.setStrokeWidth(dp(0.45f)); p.setColor(0x55808A99);
            canvas.drawRoundRect(new RectF(-dp(7.5f),-dp(2.6f),dp(10.5f),dp(2.6f)),dp(2.4f),dp(2.4f),p);
            canvas.restore();
        }
    }
}
