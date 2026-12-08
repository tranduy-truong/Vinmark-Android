package com.project.adapters;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.project.models.Banner;
import com.project.muse_android.R;

import java.util.List;

public class BannerAdapter extends RecyclerView.Adapter<BannerAdapter.ViewHolder> {

    public interface OnBannerClickListener {
        void onBannerClick(Banner banner);
    }

    private List<Banner> banners;
    private OnBannerClickListener listener;
    private static final String BASE_URL = "https://server-testing-ymn9.onrender.com";

    public BannerAdapter(List<Banner> banners) {
        this.banners = banners;
    }

    public BannerAdapter(List<Banner> banners, OnBannerClickListener listener) {
        this.banners = banners;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_banner, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Banner banner = banners.get(position);
        String imageUrl = getFullImageUrl(banner.getImage());

        holder.backdrop.setImageDrawable(null);
        Glide.with(holder.imgBanner)
                .load(imageUrl)
                .fitCenter()
                .placeholder(R.drawable.ic_vinmark_image)
                .error(R.drawable.ic_vinmark_image)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException error, Object model,
                                                Target<Drawable> target, boolean firstResource) {
                        holder.backdrop.setImageDrawable(null);
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target,
                                                   DataSource source, boolean firstResource) {
                        if (resource instanceof BitmapDrawable) {
                            Bitmap image = ((BitmapDrawable) resource).getBitmap();
                            // A small preview supplies the colors behind the complete banner image.
                            Bitmap preview = Bitmap.createScaledBitmap(image, 12, 12, true);
                            holder.backdrop.setImageBitmap(preview);
                        }
                        return false;
                    }
                })
                .into(holder.imgBanner);

        String title = banner.getTitle();
        holder.imgBanner.setContentDescription(title == null || title.isEmpty()
                ? "Banner " + (position + 1) : title);
        holder.itemView.setOnClickListener(listener == null ? null : v -> listener.onBannerClick(banner));
        holder.itemView.setClickable(listener != null);
    }

    private String getFullImageUrl(String path) {
        if (path == null || path.isEmpty()) return null;
        if (path.startsWith("http")) return path;
        if (path.length() == 24) return BASE_URL + "/api/images/" + path;
        if (path.startsWith("/")) return BASE_URL + path;
        return BASE_URL + "/" + path;
    }

    @Override
    public void onViewRecycled(@NonNull ViewHolder holder) {
        Glide.with(holder.imgBanner).clear(holder.imgBanner);
        holder.backdrop.setImageDrawable(null);
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return banners.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView imgBanner;
        final ImageView backdrop;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgBanner = itemView.findViewById(R.id.imgBannerItem);
            backdrop = itemView.findViewById(R.id.bannerBackdrop);
            backdrop.setColorFilter(0x32000000);
        }
    }
}
