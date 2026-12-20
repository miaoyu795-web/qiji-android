package com.example.hello;

import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.hello.data.dto.LatLngDto;
import com.example.hello.data.local.AppDatabase;
import com.example.hello.data.local.entity.*;
import com.example.hello.data.repository.ForumRepository;
import com.example.hello.data.repository.RideRepository;
import com.example.hello.domain.fit.GarminFitParser;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends RideUi {
    private static final String SELF="local-rider";
    private static final String[] TABS={"论坛","最好记录","地图","主页"};
    private static final int[] ICONS={R.drawable.ic_chat,R.drawable.ic_cup,R.drawable.ic_map,R.drawable.ic_home};
    private static final int DECIMAL=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String[]> picker=registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)importTrack(uri);});
    private AppDatabase db;
    private ForumRepository forum;
    private RideRepository rides;
    private ScrollView scroll;
    private LinearLayout tabs;
    private int tab=3, generation;
    private String selectedId;
    private boolean distanceMode;
    private int page;
    private int weeklyGoal;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main),(v,insets)->{
            Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
        if(saved!=null) {
            tab=saved.getInt("tab",3);
            selectedId=saved.getString("selected");
            distanceMode=saved.getBoolean("distance");
            page=saved.getInt("page");
        }
        weeklyGoal=getPreferences(MODE_PRIVATE).getInt("goal",100);
        scroll=findViewById(R.id.scroll);
        tabs=findViewById(R.id.tabs);
        content=findViewById(R.id.content);
        db=AppDatabase.getInstance(this);
        forum=new ForumRepository(db,SELF);
        rides=new RideRepository(db,new GarminFitParser(),()->SELF);
        showTab(tab);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("tab",tab);
        out.putString("selected",selectedId);
        out.putBoolean("distance",distanceMode);
        out.putInt("page",page);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        generation++;
        io.shutdown();
        super.onDestroy();
    }

    private interface Job { Runnable execute() throws Exception; }

    private void run(Job job) {
        int ticket=generation;
        io.execute(()->{
            try {
                Runnable done=job.execute();
                runOnUiThread(()->{if(ticket==generation && !isFinishing())done.run();});
            } catch(Exception e) {
                android.util.Log.e("RideUI","Local operation failed",e);
                runOnUiThread(()->{
                    if(ticket==generation) toast(e instanceof IOException && e.getMessage()!=null
                            ? e.getMessage() : "操作失败，请检查输入或文件格式");
                });
            }
        });
    }

    private void toast(String text) { Toast.makeText(this,text,Toast.LENGTH_SHORT).show(); }

    private void showTab(int index) {
        tab=index;
        generation++;
        tabs.removeAllViews();
        content.removeAllViews();
        scroll.scrollTo(0,0);
        for(int i=0;i<TABS.length;i++) {
            int dest=i, tint=i==index?LIME:MUTED;
            LinearLayout item=column(0);
            item.setGravity(Gravity.CENTER);
            item.setSelected(i==index);
            item.setMinimumHeight(dp(54));
            item.addView(icon(ICONS[i],tint,24),dp(24),dp(24));
            TextView text=label(TABS[i],12,tint,i==index);
            text.setGravity(Gravity.CENTER);
            text.setPadding(0,dp(4),0,0);
            item.addView(text);
            click(item,()->showTab(dest));
            flex(tabs,item);
        }
        LinearLayout header=row();
        if(index==3) {
            ImageView logo=new ImageView(this);
            logo.setImageResource(R.drawable.rider);
            logo.setBackground(shape(LIME,12));
            logo.setClipToOutline(true);
            logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            header.addView(logo,dp(40),dp(40));
            gap(header,10);
        }
        TextView title=label(index==3?"骑迹":TABS[index],25,WHITE,true);
        flex(header,title);
        ImageView user=icon(R.drawable.ic_person,WHITE,22);
        user.setBackground(shape(SOFT,25));
        user.setPadding(dp(12),dp(12),dp(12),dp(12));
        user.setContentDescription("个人资料与隐私");
        click(user,this::profile);
        header.addView(user,dp(46),dp(46));
        stack(content,header,12);
        switch(index) {
            case 0: loadForum(); break;
            case 1: run(()->{List<BestRecordEntity> b=rides.loadBestRecords(SELF,SELF); return ()->records(b);}); break;
            case 2: loadMap(); break;
            default: run(()->{List<RideEntity> list=rides.loadRides(SELF,SELF); return ()->home(list);});
        }
    }

    private static String fmt(String pattern,Object... args) {return String.format(Locale.CHINA,pattern,args);}
    private static String date(long time) {return new SimpleDateFormat("MM月dd日  HH:mm",Locale.CHINA).format(new Date(time));}
    private static String duration(long sec) {return fmt("%02d:%02d:%02d",sec/3600,sec/60%60,sec%60);}

    private void home(List<RideEntity> list) {
        Calendar week=Calendar.getInstance();
        week.add(Calendar.DATE,-((week.get(Calendar.DAY_OF_WEEK)+5)%7));
        week.set(Calendar.HOUR_OF_DAY,0);
        week.set(Calendar.MINUTE,0);
        week.set(Calendar.SECOND,0);
        week.set(Calendar.MILLISECOND,0);
        long from=week.getTimeInMillis();
        week.add(Calendar.DATE,7);
        double km=0;
        long seconds=0;
        int count=0;
        for(RideEntity r:list) {
            if(r.endTime>=from && r.endTime<week.getTimeInMillis()) {
                km+=r.totalDistanceMeters/1000;
                seconds+=r.totalDurationSeconds;
                count++;
            }
        }
        FrameLayout hero=new FrameLayout(this);
        hero.setBackground(shape(CARD,24));
        hero.setClipToOutline(true);
        ImageView image=new ImageView(this);
        image.setImageResource(R.drawable.alpine);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(image,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout info=column(20);
        info.setMinimumHeight(dp(204));
        info.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xad051014,0x4a071318,0x00000000}));
        TextView weekTitle=label("本周骑行",14,LIME,true);
        weekTitle.setCompoundDrawables(glyph(R.drawable.ic_bolt,LIME,17),null,null,null);
        weekTitle.setCompoundDrawablePadding(dp(5));
        info.addView(weekTitle);
        LinearLayout distance=row();
        distance.setGravity(Gravity.BOTTOM);
        distance.addView(number(fmt("%.1f",km),53));
        TextView unit=label("km",18,WHITE,true);
        unit.setPadding(dp(7),0,0,dp(7));
        distance.addView(unit);
        stack(info,distance,4);
        info.addView(new View(this),new LinearLayout.LayoutParams(1,dp(20),1));
        LinearLayout summary=row();
        summary.addView(metric("骑行时长",duration(seconds)));
        gap(summary,24);
        summary.addView(metric("次数",String.valueOf(count)));
        info.addView(summary);
        hero.addView(info);
        stack(content,hero,16);

        LinearLayout actions=row();
        flex(actions,button("记录骑行",R.drawable.ic_plus,true,this::manual));
        gap(actions,12);
        flex(actions,button("导入 FIT / GPX",R.drawable.ic_up,false,this::pickTrack));
        stack(content,actions,14);

        LinearLayout goal=panel();
        LinearLayout heading=row();
        flex(heading,label("每周目标",16,WHITE,true));
        heading.addView(label(fmt("%.0f%%",km*100/weeklyGoal),16,LIME,true));
        gap(heading,10);
        heading.addView(icon(R.drawable.ic_edit,MUTED,16),dp(16),dp(16));
        goal.addView(heading);
        FrameLayout bar=new FrameLayout(this);
        bar.setBackground(shape(0xff38434a,8));
        View fill=new View(this);
        fill.setBackground(shape(LIME,8));
        double fraction=Math.min(1,km/weeklyGoal);
        bar.addView(fill,0,-1);
        bar.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol)fill.setLayoutParams(new FrameLayout.LayoutParams((int)((r-l)*fraction),-1));
        });
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(7));
        params.topMargin=dp(16);
        goal.addView(bar,params);
        stack(goal,label(fmt("%.1f / %d km",km,weeklyGoal),13,MUTED,false),11);
        click(goal,this::editGoal);
        section("最近骑行",list.isEmpty()?null:"全部记录",()->chooseRide(list));
        if(list.isEmpty()) empty("还没有骑行记录","手动记录，或导入 FIT / GPX 骑行文件");
        for(int i=0;i<Math.min(4,list.size());i++)rideCard(list.get(i));
    }

    private LinearLayout metric(String title,String value) {
        LinearLayout col=column(0);
        col.addView(label(title,12,0xffc7d1d6,false));
        stack(col,number(value,21),4);
        return col;
    }

    private void empty(String title,String detail) {
        FrameLayout box=new FrameLayout(this);
        box.setBackground(shape(CARD,20));
        box.setClipToOutline(true);
        box.addView(new RouteView(this,Collections.emptyList()),-1,-1);
        LinearLayout body=column(20);
        body.setMinimumHeight(dp(128));
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(label(title,17,WHITE,true));
        stack(body,label(detail,13,MUTED,false),9);
        box.addView(body);
        stack(content,box,14);
    }

    private void rideCard(RideEntity ride) {
        LinearLayout card=panel();
        LinearLayout title=row();
        title.addView(icon(R.drawable.ic_route,LIME,20),dp(20),dp(20));
        gap(title,7);
        flex(title,label(date(ride.startTime),14,MUTED,false));
        title.addView(icon(R.drawable.ic_arrow,WHITE,18),dp(18),dp(18));
        card.addView(title);
        stack(card,number(fmt("%.2f km     %s",ride.totalDistanceMeters/1000,duration(ride.totalDurationSeconds)),23),10);
        click(card,()->{selectedId=ride.rideId;showTab(2);});
    }

    private void editGoal() {
        LinearLayout form=column(20);
        EditText edit=input(form,"每周公里数",String.valueOf(weeklyGoal),InputType.TYPE_CLASS_NUMBER);
        dialog("每周目标（km）",form,"保存",()->{
            int n;
            try {n=Integer.parseInt(edit.getText().toString());} catch(Exception e){n=0;}
            if(n<=0){edit.setError("请输入正整数");return false;}
            weeklyGoal=n;
            getPreferences(MODE_PRIVATE).edit().putInt("goal",n).apply();
            showTab(3);
            return true;
        });
    }

    private void manual() {
        LinearLayout form=column(20);
        form.addView(label("结束时间为现在，手动记录不计入最好成绩。",13,MUTED,false));
        EditText km=input(form,"距离（km）","",DECIMAL);
        EditText duration=input(form,"骑行时长（分钟）","",InputType.TYPE_CLASS_NUMBER);
        dialog("记录骑行",form,"保存",()->{
            try {
                double meters=Double.parseDouble(km.getText().toString())*1000;
                int min=Integer.parseInt(duration.getText().toString());
                if(!(meters>0) || !Double.isFinite(meters) || min<=0)throw new NumberFormatException();
                run(()->{rides.logRide(SELF,System.currentTimeMillis(),meters,min);return ()->showTab(3);});
                return true;
            } catch(NumberFormatException e){toast("请填写有效的距离和时长");return false;}
        });
    }

    private void pickTrack() { picker.launch(new String[]{"*/*"}); }

    private void importTrack(Uri uri) {
        toast("正在读取骑行文件");
        run(()->{
            try(InputStream input=getContentResolver().openInputStream(uri)) {
                RideEntity saved=RideFileReader.read(input,getCacheDir(),rides,SELF);
                return ()->{selectedId=saved.rideId;showTab(2);toast("导入成功");};
            }
        });
    }

    private void profile() {
        run(()->{
            UserEntity existing=db.userDao().loadById(SELF);
            UserEntity user=existing==null?new UserEntity(SELF):existing;
            return ()->{
                LinearLayout form=column(20);
                EditText name=input(form,"昵称",user.displayName,InputType.TYPE_CLASS_TEXT);
                EditText bio=input(form,"个性签名",user.signature,InputType.TYPE_CLASS_TEXT);
                MaterialSwitch tracks=toggle(form,"分享骑行记录",user.shareRides);
                MaterialSwitch best=toggle(form,"分享最好记录",user.shareBestRecords);
                stack(form,label("资料与分享偏好只保存在本机。",13,MUTED,false),8);
                dialog("个人资料与隐私",form,"保存",()->{
                    user.displayName=name.getText().toString().trim();
                    user.signature=bio.getText().toString().trim();
                    user.shareRides=tracks.isChecked();
                    user.shareBestRecords=best.isChecked();
                    user.updatedAt=System.currentTimeMillis();
                    run(()->{
                        if(existing==null) db.userDao().insert(user);
                        else db.userDao().update(user);
                        return ()->{toast("已保存");showTab(tab);};
                    });
                    return true;
                });
            };
        });
    }

    private MaterialSwitch toggle(LinearLayout parent,String title,boolean checked) {
        MaterialSwitch toggle=new MaterialSwitch(this);
        toggle.setText(title);
        toggle.setChecked(checked);
        stack(parent,toggle,8);
        return toggle;
    }

    private void records(List<BestRecordEntity> list) {
        LinearLayout modes=row();
        flex(modes,button("功率",R.drawable.ic_bolt,!distanceMode,()->{distanceMode=false;showTab(1);}));
        gap(modes,10);
        flex(modes,button("距离",R.drawable.ic_route,distanceMode,()->{distanceMode=true;showTab(1);}));
        stack(content,modes,18);
        Map<MetricType,BestRecordEntity> best=new EnumMap<>(MetricType.class);
        for(BestRecordEntity b:list)best.put(b.metricType,b);
        section(distanceMode?"最快用时":"最佳功率","导入 FIT / GPX",this::pickTrack);
        LinearLayout card=panel();
        if(distanceMode) {
            int[] km={1,5,20,50,100};
            for(int n:km) score(card,n+" km",best.get(MetricType.valueOf("DIST_"+n+"K")),n);
        } else {
            MetricType[] types={MetricType.POWER_MAX,MetricType.POWER_3S,MetricType.POWER_5S,
                    MetricType.POWER_10S,MetricType.POWER_8MIN,MetricType.POWER_20MIN,MetricType.FTP};
            String[] names={"瞬时峰值","3 秒","5 秒","10 秒","8 分钟","20 分钟","FTP 估算"};
            for(int i=0;i<types.length;i++)score(card,names[i],best.get(types[i]),0);
        }
        stack(content,label(distanceMode?"根据带时间戳的轨迹计算，点击成绩查看骑行。":"需要带功率数据的轨迹。FTP 按最佳 20 分钟功率的 95% 估算。",13,MUTED,false),14);
    }

    private void score(LinearLayout card,String title,BestRecordEntity record,int km) {
        LinearLayout line=row();
        line.setMinimumHeight(dp(58));
        line.addView(icon(km>0?R.drawable.ic_clock:R.drawable.ic_bolt,record==null?MUTED:LIME,19),dp(19),dp(19));
        gap(line,10);
        LinearLayout left=column(0);
        left.addView(label(title,16,WHITE,true));
        flex(line,left);
        if(record==null) line.addView(label(km>0?"— : —":"— W",16,MUTED,false));
        else {
            stack(left,label(date(record.achievedAt),12,MUTED,false),3);
            line.addView(number(km>0?duration(Math.round(km*1000/record.value)):fmt("%.1f W",record.value),20));
            click(line,()->{selectedId=record.rideId;showTab(2);});
        }
        if(card.getChildCount()>0) {
            View divider=new View(this);
            divider.setBackgroundColor(SOFT);
            card.addView(divider,-1,dp(1));
        }
        stack(card,line,0);
    }

    private void chooseRide(List<RideEntity> list) {
        String[] labels=new String[list.size()];
        for(int i=0;i<list.size();i++) {
            RideEntity r=list.get(i);
            labels[i]=date(r.startTime)+fmt("    %.2f km",r.totalDistanceMeters/1000);
        }
        new MaterialAlertDialogBuilder(this).setTitle("选择骑行").setItems(labels,(d,i)->{
            selectedId=list.get(i).rideId;
            showTab(2);
        }).show();
    }

    private void loadMap() {
        String id=selectedId;
        run(()->{
            List<RideEntity> list=rides.loadRides(SELF,SELF);
            RideEntity chosen=list.isEmpty()?null:list.get(0);
            for(RideEntity r:list)if(r.rideId.equals(id))chosen=r;
            RideEntity current=chosen;
            List<LatLngDto> line=current==null?Collections.emptyList():rides.getTrackPolyline(current.rideId);
            return ()->{
                section("轨迹预览",list.isEmpty()?null:"切换骑行",()->chooseRide(list));
                if(line.isEmpty())empty(current==null?"还没有轨迹":"这次骑行没有定位点","导入带时间和坐标的 FIT / GPX 查看路线");
                else {
                    RouteView map=new RouteView(this,line);
                    map.setBackground(shape(CARD,20));
                    map.setClipToOutline(true);
                    LinearLayout.LayoutParams box=new LinearLayout.LayoutParams(-1,dp(320));
                    box.topMargin=dp(12);
                    content.addView(map,box);
                    stack(content,label("绿色起点    ·    白色终点    ·    北向上",13,MUTED,false),10);
                }
                if(current!=null) {
                    LinearLayout details=panel();
                    details.addView(label(date(current.startTime),15,LIME,true));
                    LinearLayout values=row();
                    flex(values,metric("距离",fmt("%.2f km",current.totalDistanceMeters/1000)));
                    flex(values,metric("骑行时长",duration(current.totalDurationSeconds)));
                    stack(details,values,16);
                }
                stack(content,button("导入 FIT / GPX",R.drawable.ic_up,true,this::pickTrack),18);
            };
        });
    }

    private void loadForum() {
        int offset=page*20;
        run(()->{
            List<ForumPostEntity> posts=forum.listPosts(20,offset);
            Set<String> liked=new HashSet<>();
            for(ForumPostEntity post:posts)if(db.likeDao().exists(post.postId,SELF))liked.add(post.postId);
            UserEntity user=db.userDao().loadById(SELF);
            String author=user==null||user.displayName==null||user.displayName.isEmpty()?"我":user.displayName;
            return ()->{
                stack(content,button("写帖子",R.drawable.ic_plus,true,()->compose(null)),18);
                section("骑友动态",null,null);
                stack(content,label("帖子和互动仅保存在本机",13,MUTED,false),6);
                if(posts.isEmpty())empty("这里还没有帖子","写下今天的路线、装备或骑行心得");
                for(ForumPostEntity post:posts)postCard(post,author,liked.contains(post.postId));
                if(page>0)stack(content,button("上一页",0,false,()->{page--;showTab(0);}),12);
                if(posts.size()==20)stack(content,button("下一页",0,false,()->{page++;showTab(0);}),12);
            };
        });
    }

    private void postCard(ForumPostEntity post,String author,boolean liked) {
        LinearLayout card=panel();
        boolean own=SELF.equals(post.authorUserId);
        LinearLayout head=row();
        flex(head,label((own?author:"骑友")+"   ·   "+date(post.createdAt),13,MUTED,false));
        if(own) {
            TextView more=label("管理",14,LIME,true);
            more.setMinHeight(dp(40));
            more.setGravity(Gravity.CENTER);
            click(more,()->new MaterialAlertDialogBuilder(this).setItems(new String[]{"编辑","删除"},(d,i)->{
                if(i==0)compose(post);
                else new MaterialAlertDialogBuilder(this).setTitle("删除帖子及关联互动？")
                    .setNegativeButton("取消",null).setPositiveButton("删除",(dialog,which)->
                        run(()->{forum.deletePost(post.postId);return ()->showTab(0);})).show();
            }).show());
            head.addView(more);
        }
        stack(card,head,0);
        stack(card,label(post.title,19,WHITE,true),8);
        stack(card,label(post.content,15,WHITE,false),10);
        LinearLayout actions=row();
        flex(actions,button("点赞 "+post.likeCount,R.drawable.ic_heart,liked,()->run(()->{
            forum.toggleLike(post.postId,SELF);
            return ()->{showTab(0);};
        })));
        gap(actions,10);
        flex(actions,button("评论 "+post.commentCount,R.drawable.ic_chat,false,()->comments(post)));
        stack(card,actions,16);
    }

    private void compose(ForumPostEntity post) {
        LinearLayout form=column(20);
        EditText title=input(form,"标题",post==null?"":post.title,InputType.TYPE_CLASS_TEXT);
        EditText body=input(form,"分享骑行心得",post==null?"":post.content,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        body.setMinLines(3);
        dialog(post==null?"写帖子":"编辑帖子",form,"保存到本机",()->{
            String t=title.getText().toString().trim(),s=body.getText().toString().trim();
            if(t.isEmpty()||s.isEmpty()){toast("请填写标题和正文");return false;}
            run(()->{
                if(post==null)forum.createPost(SELF,t,s);
                else forum.updatePost(post.postId,t,s);
                return ()->{if(post==null)page=0;showTab(0);};
            });
            return true;
        });
    }

    private void comments(ForumPostEntity post) {
        run(()->{
            List<CommentEntity> list=forum.loadComments(post.postId);
            return ()->{
                LinearLayout form=column(20);
                if(list.isEmpty())form.addView(label("还没有评论",14,MUTED,false));
                for(CommentEntity c:list) {
                    boolean mine=SELF.equals(c.authorUserId);
                    LinearLayout line=row();
                    flex(line,label((mine?"我":"骑友")+"  "+c.content,15,WHITE,false));
                    if(mine) {
                        TextView delete=label("删除",13,MUTED,false);
                        delete.setMinHeight(dp(44));
                        delete.setGravity(Gravity.CENTER);
                        click(delete,()->new MaterialAlertDialogBuilder(this).setTitle("删除这条评论？")
                            .setNegativeButton("取消",null).setPositiveButton("删除",(d,i)->run(()->{
                                forum.deleteComment(c.commentId);
                                return ()->{form.removeView(line);showTab(0);};
                            })).show());
                        line.addView(delete);
                    }
                    stack(form,line,8);
                }
                EditText edit=input(form,"写评论","",InputType.TYPE_CLASS_TEXT);
                dialog("评论",form,"发送",()->{
                    String s=edit.getText().toString().trim();
                    if(s.isEmpty()){edit.setError("请输入评论");return false;}
                    run(()->{forum.addComment(post.postId,SELF,s,null);return ()->showTab(0);});
                    return true;
                });
            };
        });
    }
}
