package com.edisound.player.ui.widget;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.edisound.player.R;
import com.edisound.player.skins.zune.QwertyRotaryDecoder;
import com.edisound.player.utils.ThemeUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Custom Folder Chooser Dialog designed for Android 4.3 (API 18) and BlackBerry Q10.
 * Allows browsing the local file system and selecting a music root directory.
 */
public class FolderChooserDialog {

    public interface OnFolderSelectedListener {
        void onFolderSelected(File folder);
    }

    private final Context mContext;
    private File mCurrentDir;
    private final OnFolderSelectedListener mListener;
    private Dialog mDialog;

    private TextView mTxtCurrentPath;
    private ListView mListFolders;
    private TextView mTxtEmpty;
    private FolderAdapter mAdapter;
    private boolean mIsZuneMode;
    private boolean mIsTurntableMode;
    private Typeface mZuneFredoka;
    private Typeface mZuneRubik;
    private Typeface mZuneRubikBold;
    private final QwertyRotaryDecoder mRotaryDecoder = new QwertyRotaryDecoder();

    public FolderChooserDialog(Context context, String initialPath, OnFolderSelectedListener listener) {
        this.mContext = context;
        this.mListener = listener;
        this.mCurrentDir = resolveInitialDirectory(initialPath);
    }

    private File resolveInitialDirectory(String initialPath) {
        if (initialPath != null && !initialPath.trim().isEmpty()) {
            File init = new File(initialPath);
            if (init.exists() && init.isDirectory()) {
                return init;
            }
        }

        // Check BlackBerry 10 removable MicroSD card
        File bbRemovableSd = new File("/accounts/1000/removable/sdcard");
        if (bbRemovableSd.exists() && bbRemovableSd.isDirectory()) {
            File bbMusic = new File(bbRemovableSd, "Music");
            if (bbMusic.exists() && bbMusic.isDirectory()) return bbMusic;
            return bbRemovableSd;
        }

        // BlackBerry 10 shared music folder in Android Runtime
        File bbSharedMusic = new File("/accounts/1000/shared/music");
        if (bbSharedMusic.exists() && bbSharedMusic.isDirectory()) {
            return bbSharedMusic;
        }

        File bbShared = new File("/accounts/1000/shared");
        if (bbShared.exists() && bbShared.isDirectory()) {
            return bbShared;
        }

        File emulated = new File("/storage/emulated/0");
        if (emulated.exists() && emulated.isDirectory()) {
            return emulated;
        }

        // Standard Android Music directory
        try {
            File musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
            if (musicDir != null && musicDir.exists() && musicDir.isDirectory()) {
                return musicDir;
            }
        } catch (Exception ignored) {}

        // SD Card / Internal storage
        try {
            File ext = Environment.getExternalStorageDirectory();
            if (ext != null && ext.exists() && ext.isDirectory()) {
                return ext;
            }
        } catch (Exception ignored) {}

        File sdcard = new File("/sdcard");
        if (sdcard.exists() && sdcard.isDirectory()) {
            return sdcard;
        }

        return new File("/");
    }

    public void show() {
        LayoutInflater inflater = LayoutInflater.from(mContext);
        View dialogView = inflater.inflate(R.layout.dialog_folder_chooser, null);
        String activeSkin = ThemeUtils.getPlayerSkin(mContext);
        mIsZuneMode = ThemeUtils.SKIN_ZUNE_3D.equals(activeSkin);
        mIsTurntableMode = ThemeUtils.SKIN_TURNTABLE_AIR.equals(activeSkin);
        if (mIsZuneMode) {
            try { mZuneFredoka = Typeface.createFromAsset(mContext.getAssets(), "fonts/Fredoka-Bold.ttf"); } catch (Throwable ignored) {}
            try { mZuneRubik = Typeface.createFromAsset(mContext.getAssets(), "fonts/Rubik-Regular.ttf"); } catch (Throwable ignored) {}
            try { mZuneRubikBold = Typeface.createFromAsset(mContext.getAssets(), "fonts/Rubik-Bold.ttf"); } catch (Throwable ignored) {}
        }

        TextView txtTitle = (TextView) dialogView.findViewById(R.id.txt_chooser_title);
        mTxtCurrentPath = (TextView) dialogView.findViewById(R.id.txt_current_path);
        mListFolders = (ListView) dialogView.findViewById(R.id.list_folders);
        mTxtEmpty = (TextView) dialogView.findViewById(R.id.txt_empty_folders);
        Button btnCancel = (Button) dialogView.findViewById(R.id.btn_cancel_chooser);
        Button btnSelect = (Button) dialogView.findViewById(R.id.btn_select_folder);
        Button btnQuickSdcard = (Button) dialogView.findViewById(R.id.btn_quick_sdcard);
        Button btnQuickInternal = (Button) dialogView.findViewById(R.id.btn_quick_internal);
        Button btnQuickEmulated = (Button) dialogView.findViewById(R.id.btn_quick_emulated);

        if (mIsZuneMode) {
            float density = mContext.getResources().getDisplayMetrics().density;
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xF20D1017);
            bg.setCornerRadius(10f * density);
            bg.setStroke(Math.max(1, Math.round(1.5f * density)), 0x4D00F0FF);
            dialogView.setBackgroundDrawable(bg);

            if (txtTitle != null) {
                txtTitle.setTextColor(0xFFFFFFFF);
                txtTitle.setTextSize(18f);
                if (mZuneFredoka != null) txtTitle.setTypeface(mZuneFredoka, Typeface.NORMAL);
            }
            if (mTxtCurrentPath != null) {
                mTxtCurrentPath.setTextColor(0xFF00F0FF);
                if (mZuneRubik != null) mTxtCurrentPath.setTypeface(mZuneRubik, Typeface.NORMAL);
            }
            if (mTxtEmpty != null && mZuneRubik != null) {
                mTxtEmpty.setTextColor(0x88FFFFFF);
                mTxtEmpty.setTypeface(mZuneRubik, Typeface.NORMAL);
            }
            Button[] quickBtns = new Button[] { btnQuickSdcard, btnQuickInternal, btnQuickEmulated };
            for (int i = 0; i < quickBtns.length; i++) {
                Button qb = quickBtns[i];
                if (qb == null) continue;
                qb.setBackgroundResource(R.drawable.bg_zune_card_surface);
                qb.setTextColor(0xFFFFFFFF);
                if (mZuneRubikBold != null) qb.setTypeface(mZuneRubikBold, Typeface.NORMAL);
            }
            if (mListFolders != null) {
                ViewGroup.LayoutParams lp = mListFolders.getLayoutParams();
                if (lp != null) {
                    lp.height = Math.round(168f * density);
                    mListFolders.setLayoutParams(lp);
                }
                mListFolders.setDivider(new ColorDrawable(0x1EFFFFFF));
                mListFolders.setDividerHeight(1);
            }
            if (mTxtEmpty != null) {
                ViewGroup.LayoutParams lp = mTxtEmpty.getLayoutParams();
                if (lp != null) {
                    lp.height = Math.round(168f * density);
                    mTxtEmpty.setLayoutParams(lp);
                }
            }
            if (btnCancel != null) {
                btnCancel.setBackgroundResource(R.drawable.bg_zune_card_surface);
                btnCancel.setTextColor(0xFFFFFFFF);
                if (mZuneRubikBold != null) btnCancel.setTypeface(mZuneRubikBold, Typeface.NORMAL);
            }
            if (btnSelect != null) {
                btnSelect.setBackgroundResource(R.drawable.bg_zune_pink_pill);
                btnSelect.setTextColor(0xFF0A0A0C);
                if (mZuneRubikBold != null) btnSelect.setTypeface(mZuneRubikBold, Typeface.NORMAL);
            }
        } else if (mIsTurntableMode) {
            float density = mContext.getResources().getDisplayMetrics().density;
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFCFFFFFF);
            bg.setCornerRadius(14f * density);
            bg.setStroke(Math.max(1, Math.round(1f * density)), 0xFFCBD5E1);
            dialogView.setBackgroundDrawable(bg);

            if (txtTitle != null) {
                txtTitle.setTextColor(0xFF0F172A);
                txtTitle.setTextSize(17f);
                txtTitle.setTypeface(Typeface.DEFAULT_BOLD);
            }
            if (mTxtCurrentPath != null) {
                mTxtCurrentPath.setTextColor(0xFF059669);
            }
            if (mTxtEmpty != null) {
                mTxtEmpty.setTextColor(0xFF64748B);
            }
            Button[] quickBtns = new Button[] { btnQuickSdcard, btnQuickInternal, btnQuickEmulated };
            for (int i = 0; i < quickBtns.length; i++) {
                Button qb = quickBtns[i];
                if (qb == null) continue;
                qb.setBackgroundResource(R.drawable.bg_ta_tab_inactive);
                qb.setTextColor(0xFF334155);
                qb.setTypeface(Typeface.DEFAULT_BOLD);
            }
            if (mListFolders != null) {
                ViewGroup.LayoutParams lp = mListFolders.getLayoutParams();
                if (lp != null) {
                    lp.height = Math.round(168f * density);
                    mListFolders.setLayoutParams(lp);
                }
                mListFolders.setDivider(new ColorDrawable(0xFFE2E8F0));
                mListFolders.setDividerHeight(1);
            }
            if (mTxtEmpty != null) {
                ViewGroup.LayoutParams lp = mTxtEmpty.getLayoutParams();
                if (lp != null) {
                    lp.height = Math.round(168f * density);
                    mTxtEmpty.setLayoutParams(lp);
                }
            }
            if (btnCancel != null) {
                btnCancel.setBackgroundResource(R.drawable.bg_ta_tab_inactive);
                btnCancel.setTextColor(0xFF334155);
                btnCancel.setTypeface(Typeface.DEFAULT_BOLD);
            }
            if (btnSelect != null) {
                btnSelect.setBackgroundResource(R.drawable.bg_ta_tab_active);
                btnSelect.setTextColor(0xFFFFFFFF);
                btnSelect.setTypeface(Typeface.DEFAULT_BOLD);
            }
        }

        mAdapter = new FolderAdapter();
        mListFolders.setAdapter(mAdapter);

        if (btnQuickSdcard != null) {
            btnQuickSdcard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    navigateToStorage(new String[]{
                            "/accounts/1000/removable/sdcard",
                            "/storage/sdcard1",
                            "/mnt/sdcard",
                            "/storage/extSdCard"
                    });
                }
            });
        }

        if (btnQuickInternal != null) {
            btnQuickInternal.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    navigateToStorage(new String[]{
                            "/accounts/1000/shared/music",
                            "/accounts/1000/shared",
                            "/storage/sdcard0",
                            "/sdcard"
                    });
                }
            });
        }

        if (btnQuickEmulated != null) {
            btnQuickEmulated.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    navigateToStorage(new String[]{
                            "/storage/emulated/0",
                            "/storage/emulated/legacy",
                            "/sdcard"
                    });
                }
            });
        }

        mListFolders.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                File item = (File) mAdapter.getItem(position);
                if (item != null) {
                    mCurrentDir = item;
                    loadDirectory();
                }
            }
        });

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mDialog != null) mDialog.dismiss();
            }
        });

        btnSelect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mListener != null && mCurrentDir != null) {
                    mListener.onFolderSelected(mCurrentDir);
                }
                if (mDialog != null) mDialog.dismiss();
            }
        });

        loadDirectory();

        mDialog = new Dialog(mContext);
        mDialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        mDialog.setContentView(dialogView);
        if (mIsZuneMode || mIsTurntableMode) {
            Window w = mDialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }
            mDialog.setOnShowListener(new DialogInterface.OnShowListener() {
                @Override
                public void onShow(DialogInterface ignored) {
                    Window curW = mDialog.getWindow();
                    if (curW != null) {
                        int dlgWidth = (int) (mContext.getResources().getDisplayMetrics().widthPixels * 0.90f);
                        curW.setLayout(dlgWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
                    }
                }
            });
            mDialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
                @Override
                public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                    if (QwertyRotaryDecoder.isBackOrDeleteKey(event)) {
                        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                            mRotaryDecoder.reset();
                            File parent = (mCurrentDir != null) ? mCurrentDir.getParentFile() : null;
                            if (parent != null && parent.exists() && parent.isDirectory()) {
                                mCurrentDir = parent;
                                loadDirectory();
                            } else {
                                mDialog.dismiss();
                            }
                        }
                        return true;
                    }
                    if (QwertyRotaryDecoder.isRingKeyEvent(event)) {
                        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                            int step = mRotaryDecoder.decodeMenuStep(event, SystemClock.uptimeMillis());
                            if (step != 0 && mListFolders != null) {
                                int dir = step > 0 ? 1 : -1;
                                int px = Math.round(31f * mContext.getResources().getDisplayMetrics().density);
                                mListFolders.smoothScrollBy(dir * px, 110);
                            }
                        }
                        return true;
                    }
                    return false;
                }
            });
            mDialog.show();
            Window curW = mDialog.getWindow();
            if (curW != null) {
                int dlgWidth = (int) (mContext.getResources().getDisplayMetrics().widthPixels * 0.90f);
                curW.setLayout(dlgWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        } else {
            DialogStyler.apply(mDialog, mContext);
            mDialog.show();
            DialogStyler.sizeWindow(mDialog, mContext);
        }
    }

    private void navigateToStorage(String[] candidatePaths) {
        for (String path : candidatePaths) {
            File f = new File(path);
            if (f.exists() && f.isDirectory()) {
                mCurrentDir = f;
                loadDirectory();
                return;
            }
        }
        if (candidatePaths.length > 0) {
            mCurrentDir = new File(candidatePaths[0]);
            loadDirectory();
        }
    }

    private void loadDirectory() {
        if (mCurrentDir == null || !mCurrentDir.exists()) return;

        mTxtCurrentPath.setText(mCurrentDir.getAbsolutePath());

        List<File> subDirs = new ArrayList<File>();
        File parent = mCurrentDir.getParentFile();
        if (parent != null) {
            // Represent parent folder as special entry
            subDirs.add(parent);
        }

        File[] files = mCurrentDir.listFiles();
        List<File> actualDirs = new ArrayList<File>();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory() && !f.getName().startsWith(".")) {
                    actualDirs.add(f);
                }
            }
            // Sort directories alphabetically
            Collections.sort(actualDirs, new Comparator<File>() {
                @Override
                public int compare(File f1, File f2) {
                    return f1.getName().compareToIgnoreCase(f2.getName());
                }
            });
            subDirs.addAll(actualDirs);
        }

        mAdapter.setItems(subDirs, parent != null);
        if (subDirs.isEmpty()) {
            mTxtEmpty.setVisibility(View.VISIBLE);
        } else {
            mTxtEmpty.setVisibility(View.GONE);
        }
    }

    private class FolderAdapter extends BaseAdapter {
        private final List<File> mItems = new ArrayList<File>();
        private boolean mHasParent = false;

        public void setItems(List<File> items, boolean hasParent) {
            mItems.clear();
            if (items != null) mItems.addAll(items);
            mHasParent = hasParent;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return mItems.size();
        }

        @Override
        public Object getItem(int position) {
            if (position >= 0 && position < mItems.size()) {
                return mItems.get(position);
            }
            return null;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parentView) {
            ViewHolder holder;
            if (convertView == null) {
                convertView = LayoutInflater.from(mContext).inflate(R.layout.item_folder, parentView, false);
                holder = new ViewHolder();
                holder.icon = (ImageView) convertView.findViewById(R.id.img_folder_icon);
                holder.name = (TextView) convertView.findViewById(R.id.txt_folder_name);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }

            File file = (File) getItem(position);
            if (file != null) {
                if (mHasParent && position == 0) {
                    holder.name.setText(".. (Go to parent folder)");
                    holder.icon.setImageResource(R.drawable.ic_back);
                } else {
                    holder.name.setText(file.getName());
                    holder.icon.setImageResource(R.drawable.ic_folder);
                }
            }
            if (mIsZuneMode) {
                float density = mContext.getResources().getDisplayMetrics().density;
                int padV = Math.round(10f * density);
                convertView.setPadding(convertView.getPaddingLeft(), padV, convertView.getPaddingRight(), padV);
                boolean isParent = (mHasParent && position == 0);
                holder.name.setTextColor(isParent ? 0xFF00F0FF : 0xFFFFFFFF);
                Typeface tf = isParent ? mZuneRubikBold : mZuneRubik;
                if (tf != null) holder.name.setTypeface(tf, Typeface.NORMAL);
                holder.icon.setColorFilter(isParent ? 0xFF00F0FF : 0xCCFFFFFF);
            } else if (mIsTurntableMode) {
                float density = mContext.getResources().getDisplayMetrics().density;
                int padV = Math.round(10f * density);
                convertView.setPadding(convertView.getPaddingLeft(), padV, convertView.getPaddingRight(), padV);
                boolean isParent = (mHasParent && position == 0);
                holder.name.setTextColor(isParent ? 0xFF059669 : 0xFF0F172A);
                holder.name.setTypeface(isParent ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                holder.icon.setColorFilter(isParent ? 0xFF059669 : 0xFF475569);
            }

            return convertView;
        }

        private class ViewHolder {
            ImageView icon;
            TextView name;
        }
    }
}
