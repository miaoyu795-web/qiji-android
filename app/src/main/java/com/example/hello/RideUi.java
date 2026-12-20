package com.example.hello;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Shared components for the local cycling screens. */
abstract class RideUi extends AppCompatActivity {
    static final int INK=0xff0c1115, CARD=0xff1a2229, SOFT=0xff263039;
    static final int WHITE=0xfff5f7f8, MUTED=0xffabb8c1, LIME=0xffbffa30;
    LinearLayout content;
    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    GradientDrawable shape(int color,int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    LinearLayout column(int pad) {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));
        return v;
    }

    LinearLayout row() {
        LinearLayout v=column(0);
        v.setOrientation(LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    void stack(LinearLayout parent,View child,int top) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        lp.topMargin=dp(top);
        parent.addView(child,lp);
    }

    void flex(LinearLayout parent,View child) {
        parent.addView(child,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
    }

    void gap(LinearLayout parent,int width) { parent.addView(new View(this),dp(width),1); }

    LinearLayout panel() {
        LinearLayout card=column(17);
        card.setBackground(shape(CARD,20));
        stack(content,card,12);
        return card;
    }

    TextView label(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    TextView number(String s,int size) {
        TextView t=label(s,size,WHITE,true);
        t.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD_ITALIC));
        t.setLetterSpacing(-.035f);
        return t;
    }

    Drawable glyph(int id,int color,int size) {
        Drawable d=AppCompatResources.getDrawable(this,id).mutate();
        d.setTint(color);
        d.setBounds(0,0,dp(size),dp(size));
        return d;
    }

    ImageView icon(int id,int color,int size) {
        ImageView v=new ImageView(this);
        v.setImageDrawable(glyph(id,color,size));
        return v;
    }

    void click(View v,Runnable action) {
        v.setFocusable(true);
        v.setOnClickListener(view->action.run());
        android.util.TypedValue ripple=new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true);
        v.setForeground(getDrawable(ripple.resourceId));
    }

    TextView button(String text,int icon,boolean primary,Runnable action) {
        int color=primary?INK:WHITE;
        TextView v=label(text,15,color,true);
        v.setBackground(shape(primary?LIME:SOFT,16));
        v.setMinHeight(dp(52));
        v.setGravity(Gravity.CENTER);
        if(icon!=0) {
            v.setCompoundDrawables(glyph(icon,color,19),null,null,null);
            v.setCompoundDrawablePadding(dp(6));
            v.setPadding(dp(15),0,dp(15),0);
        }
        click(v,action);
        return v;
    }

    void section(String name,String link,Runnable action) {
        LinearLayout title=row();
        flex(title,label(name,19,WHITE,true));
        if(link!=null) {
            TextView text=label(link,13,MUTED,false);
            text.setMinHeight(dp(40));
            text.setGravity(Gravity.CENTER);
            text.setCompoundDrawables(null,null,glyph(R.drawable.ic_arrow,MUTED,16),null);
            text.setCompoundDrawablePadding(dp(6));
            click(text,action);
            title.addView(text);
        }
        stack(content,title,18);
    }

    EditText input(LinearLayout form,String hint,String value,int type) {
        EditText edit=new EditText(this);
        edit.setInputType(type);
        edit.setHint(hint);
        edit.setText(value);
        edit.setTextSize(16);
        edit.setTextColor(WHITE);
        edit.setHintTextColor(MUTED);
        edit.setMinHeight(dp(50));
        stack(form,edit,6);
        return edit;
    }

    void dialog(String title,LinearLayout form,String submit,java.util.function.BooleanSupplier save) {
        ScrollView wrap=new ScrollView(this);
        wrap.addView(form);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title).setView(wrap).setNegativeButton("取消",null)
                .setPositiveButton(submit,null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(save.getAsBoolean())dialog.dismiss();
        });
    }
}
