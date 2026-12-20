package com.example.hello;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.example.hello.data.dto.LatLngDto;

import java.util.List;

/** 等比展示本地轨迹，不加载第三方瓦片。 */
final class RouteView extends View {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path();
    private final List<LatLngDto> points;
    private final float dp = getResources().getDisplayMetrics().density;

    RouteView(Context context, List<LatLngDto> points) {
        super(context);
        this.points = points;
        setContentDescription(points.isEmpty() ? "山路插画" : "骑行轨迹，绿色起点，白色终点");
    }

    @Override protected void onDraw(Canvas c) {
        float w=getWidth(), h=getHeight();
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(dp);
        pen.setColor(0xff2a383c);
        if (points.isEmpty()) {
            for (int i=0;i<15;i++) {
                line.reset();
                line.moveTo(0,h*.88f+i*dp*4);
                line.cubicTo(w*.35f,h*.85f,w*.39f,h*.03f+i*dp*6,w*.61f,h*.45f+i*dp*5);
                line.cubicTo(w*.75f,h*.72f+i*dp*5,w*.78f,-h*.25f+i*dp*6,w,h*.27f+i*dp*5);
                c.drawPath(line,pen);
            }
            return;
        }
        for(float x=0;x<w;x+=28*dp)c.drawLine(x,0,x,h,pen);
        for(float y=0;y<h;y+=28*dp)c.drawLine(0,y,w,y,pen);
        double north=-90,south=90,east=-180,west=180;
        for(LatLngDto p:points) {
            north=Math.max(north,p.latitude); south=Math.min(south,p.latitude);
            east=Math.max(east,p.longitude); west=Math.min(west,p.longitude);
        }
        double k=Math.cos(Math.toRadians((north+south)/2));
        double scale=Math.min((w-56*dp)/Math.max((east-west)*k,1e-8),(h-56*dp)/Math.max(north-south,1e-8));
        line.reset();
        float sx=0,sy=0,x=0,y=0;
        for(int i=0;i<points.size();i++) {
            LatLngDto p=points.get(i);
            x=(float)(w/2+(p.longitude-(east+west)/2)*k*scale);
            y=(float)(h/2-(p.latitude-(north+south)/2)*scale);
            if(i==0)line.moveTo(sx=x,sy=y);
            else line.lineTo(x,y);
        }
        pen.setColor(0xffbffa30);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeWidth(3*dp);
        c.drawPath(line,pen);
        pen.setStyle(Paint.Style.FILL);
        c.drawCircle(sx,sy,7*dp,pen);
        pen.setColor(0xffffffff);
        c.drawCircle(x,y,5*dp,pen);
    }
}
