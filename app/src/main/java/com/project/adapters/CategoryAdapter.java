package com.project.adapters;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.project.models.Category;
import com.project.muse_android.R;
import com.project.muse_android.databinding.ItemCategoryBinding;

import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.ViewHolder> {

    public interface OnCategoryClickListener {
        void onCategoryClick(Category category);
    }

    private List<Category> categories;
    private OnCategoryClickListener listener;
    private int selectedPosition = -1;
    private boolean isSelectionEnabled = true;
    private boolean homeStyle;
    private boolean gridCells;

    public void setGridCells(boolean gridCells) {
        this.gridCells = gridCells;
    }
    public void setHomeStyle(boolean homeStyle) { this.homeStyle = homeStyle; }
    private static final String BASE_URL = "https://server-testing-ymn9.onrender.com";

    public CategoryAdapter(List<Category> categories, OnCategoryClickListener listener) {
        this.categories = categories;
        this.listener = listener;
    }

    public void setSelectionEnabled(boolean selectionEnabled) {
        this.isSelectionEnabled = selectionEnabled;
    }

    public void setSelectedCategoryId(String categoryId) {
        int oldPos = selectedPosition;
        selectedPosition = -1;
        
        if (categoryId != null && !categoryId.isEmpty()) {
            for (int i = 0; i < categories.size(); i++) {
                if (categories.get(i).getId().equals(categoryId)) {
                    selectedPosition = i;
                    break;
                }
            }
        }
        
        if (oldPos != -1 && oldPos < getItemCount()) notifyItemChanged(oldPos);
        if (selectedPosition != -1) notifyItemChanged(selectedPosition);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCategoryBinding binding = homeStyle
                ? ItemCategoryBinding.bind(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_home_category, parent, false))
                : ItemCategoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        if (homeStyle) {
            ViewGroup.LayoutParams params = binding.getRoot().getLayoutParams();
            params.width = gridCells ? ViewGroup.LayoutParams.MATCH_PARENT : (parent.getResources().getDisplayMetrics().widthPixels - Math.round(16 * parent.getResources().getDisplayMetrics().density)) / 5;
            binding.getRoot().setLayoutParams(params);
        }
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Category category = categories.get(position);
        holder.binding.txtCategoryName.setText(homeStyle ? category.getName() : category.getName().toUpperCase());
        
        boolean isSelected = isSelectionEnabled && (position == selectedPosition);

        if (homeStyle) {
            holder.binding.layoutContainer.setBackgroundResource(isSelected ? R.drawable.bg_vinmark_buy : 0);
            holder.binding.txtCategoryName.setTextColor(isSelected ? 0xff476900 : 0xff19291e);
            holder.binding.txtCategoryName.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
            holder.binding.cardCategory.setCardElevation(0);
            if (gridCells) {
                holder.binding.cardCategory.setCardBackgroundColor(
                        ContextCompat.getColor(holder.itemView.getContext(), R.color.vinmark_page));
                holder.binding.txtCategoryName.setTextSize(12);
            }
        } else if (isSelected) {
            holder.itemView.setScaleX(1.15f);
            holder.itemView.setScaleY(1.15f);

            holder.binding.txtCategoryName.setTypeface(null, Typeface.BOLD);
            holder.binding.txtCategoryName.setTextColor(Color.parseColor("#FB6F92")); // Pink color

            holder.binding.cardCategory.setCardElevation(12f);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                holder.binding.cardCategory.setOutlineSpotShadowColor(Color.parseColor("#FB6F92"));
                holder.binding.cardCategory.setOutlineAmbientShadowColor(Color.parseColor("#FB6F92"));
            }
        } else {
            holder.itemView.setScaleX(1.0f);
            holder.itemView.setScaleY(1.0f);
            holder.binding.layoutContainer.setBackground(null);
            holder.binding.txtCategoryName.setTypeface(null, Typeface.NORMAL);
            holder.binding.txtCategoryName.setTextColor(Color.parseColor("#666666"));

            holder.binding.cardCategory.setCardElevation(2f);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                holder.binding.cardCategory.setOutlineSpotShadowColor(Color.BLACK);
                holder.binding.cardCategory.setOutlineAmbientShadowColor(Color.BLACK);
            }
        }

        Glide.with(holder.itemView.getContext()).clear(holder.binding.imgCategory);
        String imageUrl = category.getImageUrl();
        if (imageUrl != null) {

            holder.binding.imgCategory.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            holder.binding.imgCategory.setPadding(0, 0, 0, 0);

            if (!imageUrl.startsWith("http")) {
                if (gridCells && com.project.network.HomeApiClient.usesVinmarkCatalog()) {
                    imageUrl = com.project.muse_android.BuildConfig.CATALOG_BASE_URL
                            + (imageUrl.startsWith("/") ? imageUrl.substring(1) : imageUrl);
                } else {
                    imageUrl = BASE_URL + (imageUrl.startsWith("/") ? "" : "/") + imageUrl;
                }
            }
            Glide.with(holder.itemView.getContext())
                    .load(imageUrl)
                    .placeholder(gridCells ? R.drawable.ic_vinmark_image : android.R.drawable.ic_menu_gallery)
                    .error(gridCells ? R.drawable.ic_vinmark_image : android.R.drawable.ic_menu_report_image)
                    .into(holder.binding.imgCategory);
        } else {
            if ("all".equals(category.getId())) {
                holder.binding.imgCategory.setImageResource(homeStyle ? R.drawable.ic_vinmark_grid : R.drawable.logo);

                holder.binding.imgCategory.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                int padding = (int) (12 * holder.itemView.getResources().getDisplayMetrics().density);
                holder.binding.imgCategory.setPadding(padding, padding, padding, padding);
            } else {
                holder.binding.imgCategory.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                holder.binding.imgCategory.setPadding(0, 0, 0, 0);
                holder.binding.imgCategory.setImageResource(android.R.drawable.ic_menu_gallery);
            }
        }

        holder.itemView.setOnClickListener(v -> {
            if (isSelectionEnabled) {
                int oldPos = selectedPosition;
                selectedPosition = holder.getBindingAdapterPosition();
                if (oldPos != selectedPosition) {
                    if (oldPos >= 0) notifyItemChanged(oldPos);
                    notifyItemChanged(selectedPosition);
                }
            }

            if (listener != null) {
                listener.onCategoryClick(category);
            }
        });
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public ItemCategoryBinding binding;

        public ViewHolder(@NonNull ItemCategoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}


