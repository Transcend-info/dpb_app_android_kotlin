package com.transcend.bcr.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.recyclerview.widget.RecyclerView
import com.transcend.bcr.R
import com.transcend.bcr.home.DPBInfo
import java.util.ArrayList

class ThumbnailAdapter() : RecyclerView.Adapter<ThumbnailAdapter.ThumbnailViewHolder>() {
    private var mList = MutableList<Bitmap?>(0) { null } // 初始為空列表
    private var mContext: Context? = null

    constructor(context: Context?) : this() {
        mContext = context
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ThumbnailViewHolder {
        return ThumbnailViewHolder(
            LayoutInflater.from(mContext).inflate(R.layout.item_thumbnail, parent, false)
        )
    }

    @SuppressLint("NotifyDataSetChanged")
    fun initializeList(size: Int) {
//        repeat(size) {
//            mList.add(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)) // 添加空白图片占位
//        }// 預設為空數據
//        notifyDataSetChanged()
    }

    override fun onBindViewHolder(holder: ThumbnailViewHolder, position: Int) {
//        holder.imageView.setImageBitmap(mList[position])
//        val layoutParams = holder.imageView.layoutParams
//        layoutParams.width = (DPBInfo.screen * 0.5).toInt()/3
//        holder.imageView.layoutParams = layoutParams
        val bitmap = mList[position]
        if (bitmap != null) {
            holder.imageView.setImageBitmap(bitmap)
            holder.bufferProgressbar.visibility = View.GONE // 隱藏 ProgressBar
        } else {
            holder.imageView.setImageResource(0) // 移除圖片
            holder.bufferProgressbar.visibility = View.VISIBLE // 顯示 ProgressBar
        }

        // 動態調整寬度（可根據需求調整）
        val layoutParams = holder.imageView.layoutParams
        layoutParams.width = (DPBInfo.screen * 0.5).toInt()/3
        holder.imageView.layoutParams = layoutParams
    }

    override fun getItemCount(): Int {
        return mList.size
    }

    fun updateThumb(count:Int,position: Int, bitmap: Bitmap) {
        if(mList.size==0){
            mList = MutableList(count) { null }
            notifyDataSetChanged()
        }
        mList[position] = bitmap
        notifyItemChanged(position) // 只刷新指定項目
    }

    fun clear() {
        mList.clear()
    }

    class ThumbnailViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        var imageView: ImageView = itemView.findViewById(R.id.thumbnail)
        var bufferProgressbar: ProgressBar = itemView.findViewById(R.id.buffering)
    }
}