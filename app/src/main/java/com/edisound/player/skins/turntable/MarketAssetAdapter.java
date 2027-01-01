package com.edisound.player.skins.turntable;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.edisound.player.R;

import java.util.ArrayList;
import java.util.List;

public class MarketAssetAdapter extends BaseAdapter {

    private final Context mContext;
    private final LayoutInflater mInflater;
    private List<MarketAsset> mAssets = new ArrayList<MarketAsset>();
    private String mTargetCurrency = "IDR";
    private String mSelectedAssetId = "";

    public MarketAssetAdapter(Context context) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
    }

    public void setAssets(List<MarketAsset> assets) {
        if (assets != null) {
            mAssets = new ArrayList<MarketAsset>(assets);
        } else {
            mAssets.clear();
        }
        notifyDataSetChanged();
    }

    public void setTargetCurrency(String currency) {
        if (currency != null) {
            mTargetCurrency = currency;
            notifyDataSetChanged();
        }
    }

    public void setSelectedAssetId(String id) {
        mSelectedAssetId = id != null ? id : "";
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return mAssets.size();
    }

    @Override
    public Object getItem(int position) {
        return mAssets.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = mInflater.inflate(R.layout.item_market_asset, parent, false);
            holder = new ViewHolder();
            holder.txtFlag = (TextView) convertView.findViewById(R.id.txt_item_mkt_flag);
            holder.imgIcon = (ImageView) convertView.findViewById(R.id.img_item_mkt_icon);
            holder.txtTicker = (TextView) convertView.findViewById(R.id.txt_item_mkt_ticker);
            holder.txtName = (TextView) convertView.findViewById(R.id.txt_item_mkt_name);
            holder.txtPrice = (TextView) convertView.findViewById(R.id.txt_item_mkt_price);
            holder.txtCheck = (TextView) convertView.findViewById(R.id.txt_item_mkt_check);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        MarketAsset asset = mAssets.get(position);
        if (asset != null) {
            holder.txtFlag.setText(asset.getFlagEmoji());
            Bitmap bm = MarketAssetsData.loadAssetIcon(mContext, asset);
            if (bm != null) {
                holder.imgIcon.setVisibility(View.VISIBLE);
                holder.imgIcon.setImageBitmap(bm);
                holder.txtFlag.setVisibility(View.GONE);
            } else {
                holder.imgIcon.setVisibility(View.GONE);
                holder.txtFlag.setVisibility(View.VISIBLE);
            }

            holder.txtTicker.setText(asset.getTicker());
            holder.txtName.setText(asset.getName());
            double conv = MarketAssetsData.convertAssetPrice(asset, mTargetCurrency);
            holder.txtPrice.setText(MarketAssetsData.formatCurrencyValue(conv, mTargetCurrency) + " " + mTargetCurrency);
            holder.txtCheck.setVisibility(asset.getId().equals(mSelectedAssetId) ? View.VISIBLE : View.GONE);
        }

        return convertView;
    }

    private static class ViewHolder {
        TextView txtFlag;
        ImageView imgIcon;
        TextView txtTicker;
        TextView txtName;
        TextView txtPrice;
        TextView txtCheck;
    }
}
