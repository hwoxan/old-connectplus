package com.pudim.pnetplus.adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.pudim.pnetplus.R;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

public class SpinnerAdapter extends ArrayAdapter<JSONObject> {
    private final int spinner_id;
    private final Context context;
    private static final RequestOptions requestOptions = new RequestOptions();

    // Definir cores como constantes para evitar repetição
    private static final String COLOR_GREEN = "#00FF00";
    private static final String COLOR_RED = "#FF0000";
    private static final String COLOR_WHITE = "#FFFFFF";

    public SpinnerAdapter(@NonNull Context context, int resourceId, @NonNull ArrayList<JSONObject> objects) {
        super(context, resourceId, objects);
        this.context = context;
        this.spinner_id = resourceId;
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        return getCustomView(position, convertView, parent);
    }

    @Override
    public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        return getCustomView(position, convertView, parent);
    }

    private View getCustomView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.spinner_item, parent, false);
            holder = new ViewHolder();
            holder.itemName = convertView.findViewById(R.id.itemName);
            holder.textExtra = convertView.findViewById(R.id.textExtra);
            holder.info = convertView.findViewById(R.id.info);
            holder.itemImage = convertView.findViewById(R.id.itemImage);
            holder.painelStatus = convertView.findViewById(R.id.PainelStatus);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        JSONObject item = getItem(position);
        if (item != null) {
            try {
                holder.itemName.setText(item.getString("Name"));
                updateTextColor(item, holder);
                setGradientBackground(item, holder);

                int resourceId = this.spinner_id;
                if (resourceId == R.id.serverSpinner) {
                    updateServerIcon(item, holder);
                } else if (resourceId == R.id.payloadSpinner) {
                    updatePayloadIcon(item, holder);
                }
            } catch (JSONException e) {
                Log.e("SpinnerAdapter", "Error parsing JSON", e);
            }
        }

        return convertView;
    }

    private void updateTextColor(JSONObject item, ViewHolder holder) throws JSONException {
        String textColorOne = item.optString("ColorName", COLOR_WHITE);
        holder.itemName.setTextColor(Color.parseColor(textColorOne));

        String textColorTwo = item.optString("ColorDescription", COLOR_WHITE);
        holder.info.setTextColor(Color.parseColor(textColorTwo));
    }

    private void setGradientBackground(JSONObject item, ViewHolder holder) throws JSONException {
        String colorHex = item.optString("Color", COLOR_WHITE);
        int color = Color.TRANSPARENT;
        try {
            color = Color.parseColor(colorHex);
        } catch (IllegalArgumentException e) {
            Log.w("SpinnerAdapter", "Invalid color format: " + colorHex);
        }

        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(GradientDrawable.RECTANGLE);
        gradientDrawable.setColor(color);
        gradientDrawable.setCornerRadius(convertDpToPx());

        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        layoutParams.setMargins(0, 5, 0, 5);
        holder.painelStatus.setLayoutParams(layoutParams);
        holder.painelStatus.setBackground(gradientDrawable);
    }

    private int convertDpToPx() {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(25 * density);
    }

    private void updateServerIcon(JSONObject item, ViewHolder holder) {
        try {
            String type = item.getString("TYPE").toLowerCase();
            String description = item.getString("Description").toLowerCase();
            holder.info.setText(description);

            loadImage(item.getString("FLAG"), holder.itemImage);

            if (type.contains("premium")) {
                setExtraText(holder, "PREMIUM", COLOR_GREEN);
            } else if (type.contains("free")) {
                setExtraText(holder, "FREE", COLOR_RED);
            }
        } catch (JSONException e) {
            Log.e("SpinnerAdapter", "Error parsing server data", e);
        }
    }

    private void updatePayloadIcon(JSONObject item, ViewHolder holder) {
        try {
            String info = item.getString("Info").toLowerCase();
            String description = item.getString("Description").toLowerCase();
            holder.info.setText(description);

            if (info.contains("ssl")) {
                setExtraText(holder, "SSL", COLOR_WHITE);
            } else if (info.contains("proxy")) {
                setExtraText(holder, "PROXY", COLOR_WHITE);
            } else if (info.contains("direct")) {
                setExtraText(holder, "DIRECT", COLOR_WHITE);
            } else if (info.contains("tlsws")) {
                setExtraText(holder, "TLSWS", COLOR_WHITE);
            }

            loadImage(item.getString("FLAG"), holder.itemImage);
        } catch (JSONException e) {
            Log.e("SpinnerAdapter", "Error parsing payload data", e);
        }
    }

    private void setExtraText(ViewHolder holder, String text, String color) {
        holder.textExtra.setText(text);
        holder.textExtra.setTextColor(Color.parseColor(color));
    }

    private void loadImage(String url, ImageView imageView) {
        Glide.with(getContext())
                .load(url)
                .apply(requestOptions)
                .into(imageView);
    }

    static class ViewHolder {
        TextView itemName;
        TextView textExtra;
        TextView info;
        ImageView itemImage;
        LinearLayout painelStatus;
    }
}
