package com.senac.viaja.ui.places
import android.graphics.BitmapFactory
import android.widget.ImageView
import java.util.concurrent.Executors
internal object CatalogImages{
    private val executor=Executors.newFixedThreadPool(2)
    private val client = okhttp3.OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    fun show(view:ImageView,url:String?,onLoaded: ((Boolean) -> Unit)? = null){
        val uri=runCatching{android.net.Uri.parse(url)}.getOrNull()
        val secure=uri?.scheme=="https"
        val local=uri?.scheme=="http"&&(uri.host=="127.0.0.1"||uri.host=="10.0.2.2")
        val allowed=secure||local
        view.tag=url;
        view.setImageDrawable(null);
        view.visibility=if(allowed)android.view.View.VISIBLE else android.view.View.GONE;
        if(!allowed) { onLoaded?.invoke(false); return }
        executor.execute{
            runCatching{
                val response = client.newCall(okhttp3.Request.Builder().url(requireNotNull(url)).build()).execute()
                response.use { result ->
                    require(result.isSuccessful)
                    requireNotNull(result.body()).byteStream().use {
                    stream->val out=java.io.ByteArrayOutputStream();
                    val bytes=ByteArray(8192);
                    while(true){
                        val n=stream.read(bytes);
                        if(n<0)break;
                        require(out.size()+n<=2*1024*1024);
                        out.write(bytes,0,n)
                    };
                    val data=out.toByteArray();
                    val options=BitmapFactory.Options().apply{
                        inJustDecodeBounds=true
                    };
                    BitmapFactory.decodeByteArray(data,0,data.size,options);
                    require(options.outWidth in 1..8192&&options.outHeight in 1..8192);
                    options.inSampleSize=maxOf(1,maxOf(options.outWidth,options.outHeight)/1024);
                    options.inJustDecodeBounds=false;
                    BitmapFactory.decodeByteArray(data,0,data.size,options)
                    }
                }
            }.onSuccess{
                bitmap->view.post{
                    if(view.tag==url) { view.setImageBitmap(bitmap); onLoaded?.invoke(bitmap != null) }
                }
            }.onFailure{
                view.post{
                    if(view.tag==url) { view.visibility=android.view.View.GONE; onLoaded?.invoke(false) }
                }
            }
        }
    }
}
