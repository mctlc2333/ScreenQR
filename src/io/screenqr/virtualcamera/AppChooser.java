package io.screenqr.virtualcamera;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.Executor;

final class AppChooser {
 static void open(Activity host,Executor worker,EditText selection){
  PackageManager pm=host.getPackageManager();
  int pad=(int)(16*host.getResources().getDisplayMetrics().density);
  LinearLayout container=new LinearLayout(host);
  container.setOrientation(LinearLayout.VERTICAL);container.setPadding(pad,0,pad,0);
  EditText search=new EditText(host);search.setHint("搜索应用名称或包名");search.setSingleLine(true);
  container.addView(search);
  TextView empty=new TextView(host);empty.setText("正在读取已安装应用…");empty.setPadding(0,pad,0,pad);
  container.addView(empty);
  ListView list=new ListView(host);container.addView(list,new LinearLayout.LayoutParams(-1,pad*22));
  list.setEmptyView(empty);
  AlertDialog dialog=new AlertDialog.Builder(host).setTitle("选择扫码应用").setView(container).setNegativeButton("取消",null).show();
  worker.execute(()->{
   ArrayList<Item> all=new ArrayList<>();
   try{
    for(ApplicationInfo info:pm.getInstalledApplications(0)){
     if(!info.enabled||!Destination.valid(info.packageName))continue;
     String label=info.packageName;
     try{label=info.loadLabel(pm).toString().replace('\n',' ');}catch(Exception ignored){}
     all.add(new Item(label,info.packageName,(info.flags&ApplicationInfo.FLAG_SYSTEM)!=0));
    }
    java.text.Collator collator=java.text.Collator.getInstance(Locale.CHINA);
    all.sort((a,b)->a.system==b.system?collator.compare(a.label,b.label):a.system?1:-1);
   }catch(Exception ignored){}
   host.runOnUiThread(()->{
    if(!dialog.isShowing()||host.isDestroyed())return;
    empty.setText("未找到应用，可返回手动填写包名");
    ArrayList<Item> rows=new ArrayList<>();
    ArrayAdapter<Item> adapter=new ArrayAdapter<Item>(host,android.R.layout.simple_list_item_2,android.R.id.text1,rows){
     @Override public View getView(int pos,View reusable,ViewGroup parent){
      View view=super.getView(pos,reusable,parent);Item item=getItem(pos);
      ((TextView)view.findViewById(android.R.id.text1)).setText(item.label);
      ((TextView)view.findViewById(android.R.id.text2)).setText(item.pkg);return view;
     }
    };
    list.setAdapter(adapter);
    Runnable filter=()->{
     String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);rows.clear();
     for(Item item:all)if(item.key.contains(q))rows.add(item);
     adapter.notifyDataSetChanged();list.setSelection(0);
    };
    search.addTextChangedListener(new TextWatcher(){
     public void beforeTextChanged(CharSequence s,int a,int b,int c){}
     public void onTextChanged(CharSequence s,int a,int b,int c){filter.run();}
     public void afterTextChanged(Editable s){}
    });
    list.setOnItemClickListener((v,row,pos,id)->{
     String pkg=rows.get(pos).pkg;
     if(!selection.getText().toString().equals(pkg))selection.setText(pkg);
     dialog.dismiss();
    });
    filter.run();
   });
  });
 }
 static final class Item{
  final String label,pkg,key;final boolean system;
  Item(String l,String p,boolean s){label=l;pkg=p;system=s;key=(l+" "+p).toLowerCase(Locale.ROOT);}
 }
}
