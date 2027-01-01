package com.edisound.player.ui;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.support.v4.app.DialogFragment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.edisound.player.R;
import com.edisound.player.service.PlaybackService;
import com.edisound.player.ui.widget.DialogStyler;

/**
 * Clean floating card modal for Sleep Timer, calibrated for BlackBerry Q10 (720x720).
 * Matches reference Screenshot_1-10-2026_203613_.jpeg 1:1.
 */
public class SleepTimerDialogFragment extends DialogFragment {

    @Override
    public void onStart() {
        super.onStart();
        DialogStyler.sizeWindow(getDialog(), getActivity());
    }

    private TextView mBtnClose;
    private TextView mBtn5m, mBtn10m, mBtn15m, mBtn30m, mBtn45m, mBtn60m;
    private EditText mEditCustom;
    private TextView mBtnCustomSet;
    private TextView mBtn2Songs, mBtn3Songs, mBtn4Songs, mBtn5Songs, mBtn10Songs;
    private TextView mBtnEndTrack;
    private TextView mTxtStatus;
    private TextView mBtnTurnOff;

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        if (dialog.getWindow() != null) {
            dialog.getWindow().requestFeature(Window.FEATURE_NO_TITLE);
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        return dialog;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.dialog_sleep_timer, container, false);

        mBtnClose = (TextView) view.findViewById(R.id.btn_sleep_close);
        mBtn5m = (TextView) view.findViewById(R.id.btn_sleep_5m);
        mBtn10m = (TextView) view.findViewById(R.id.btn_sleep_10m);
        mBtn15m = (TextView) view.findViewById(R.id.btn_sleep_15m);
        mBtn30m = (TextView) view.findViewById(R.id.btn_sleep_30m);
        mBtn45m = (TextView) view.findViewById(R.id.btn_sleep_45m);
        mBtn60m = (TextView) view.findViewById(R.id.btn_sleep_60m);

        mEditCustom = (EditText) view.findViewById(R.id.edit_sleep_custom);
        mBtnCustomSet = (TextView) view.findViewById(R.id.btn_sleep_custom_set);

        mBtn2Songs = (TextView) view.findViewById(R.id.btn_sleep_2songs);
        mBtn3Songs = (TextView) view.findViewById(R.id.btn_sleep_3songs);
        mBtn4Songs = (TextView) view.findViewById(R.id.btn_sleep_4songs);
        mBtn5Songs = (TextView) view.findViewById(R.id.btn_sleep_5songs);
        mBtn10Songs = (TextView) view.findViewById(R.id.btn_sleep_10songs);
        mBtnEndTrack = (TextView) view.findViewById(R.id.btn_sleep_end_track);

        mTxtStatus = (TextView) view.findViewById(R.id.txt_sleep_status);
        mBtnTurnOff = (TextView) view.findViewById(R.id.btn_sleep_turn_off);

        mBtnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });

        // Time chips
        setupTimeButton(mBtn5m, 5);
        setupTimeButton(mBtn10m, 10);
        setupTimeButton(mBtn15m, 15);
        setupTimeButton(mBtn30m, 30);
        setupTimeButton(mBtn45m, 45);
        setupTimeButton(mBtn60m, 60);

        if (mBtnCustomSet != null) {
            mBtnCustomSet.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mEditCustom != null) {
                        String text = mEditCustom.getText().toString().trim();
                        try {
                            int minutes = Integer.parseInt(text);
                            if (minutes > 0) {
                                setTimerMinutes(minutes);
                            } else {
                                Toast.makeText(getActivity(), "Enter minutes > 0", Toast.LENGTH_SHORT).show();
                            }
                        } catch (NumberFormatException e) {
                            Toast.makeText(getActivity(), "Invalid number", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });
        }

        // Songs chips
        setupSongButton(mBtn2Songs, 2);
        setupSongButton(mBtn3Songs, 3);
        setupSongButton(mBtn4Songs, 4);
        setupSongButton(mBtn5Songs, 5);
        setupSongButton(mBtn10Songs, 10);

        if (mBtnEndTrack != null) {
            mBtnEndTrack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setTimerSongs(1, "End of current track");
                }
            });
        }

        if (mBtnTurnOff != null) {
            mBtnTurnOff.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    PlaybackService service = getService();
                    if (service != null) {
                        service.cancelSleepTimer();
                        Toast.makeText(getActivity(), "Sleep timer turned off", Toast.LENGTH_SHORT).show();
                        dismiss();
                    }
                }
            });
        }

        updateStatusUI();

        return view;
    }

    private void setupTimeButton(TextView btn, final int minutes) {
        if (btn == null) return;
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setTimerMinutes(minutes);
            }
        });
    }

    private void setupSongButton(TextView btn, final int songCount) {
        if (btn == null) return;
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setTimerSongs(songCount, songCount + " songs");
            }
        });
    }

    private void setTimerMinutes(int minutes) {
        PlaybackService service = getService();
        if (service != null) {
            service.setSleepTimerMinutes(minutes);
            Toast.makeText(getActivity(), "Sleep timer set for " + minutes + " min", Toast.LENGTH_SHORT).show();
            dismiss();
        }
    }

    private void setTimerSongs(int songCount, String label) {
        PlaybackService service = getService();
        if (service != null) {
            service.setSleepTimerSongs(songCount);
            Toast.makeText(getActivity(), "Sleep timer set: " + label, Toast.LENGTH_SHORT).show();
            dismiss();
        }
    }

    private void updateStatusUI() {
        PlaybackService service = getService();
        if (service != null && service.isSleepTimerActive()) {
            if (mBtnTurnOff != null) {
                mBtnTurnOff.setVisibility(View.VISIBLE);
            }
            if (mTxtStatus != null) {
                long remMs = service.getSleepTimerRemainingTimeMs();
                int songsRem = service.getSleepTimerSongsRemaining();
                if (remMs > 0) {
                    long remMin = Math.max(1, remMs / (60 * 1000L));
                    mTxtStatus.setText("Active: ~" + remMin + " min remaining");
                } else if (songsRem > 0) {
                    mTxtStatus.setText("Active: stops after " + songsRem + " song(s)");
                }
            }
        } else {
            if (mBtnTurnOff != null) {
                mBtnTurnOff.setVisibility(View.GONE);
            }
            if (mTxtStatus != null) {
                mTxtStatus.setText("Only one timer runs at a time — picking one replaces the other.");
            }
        }
    }

    private PlaybackService getService() {
        if (getActivity() instanceof MainActivity) {
            return ((MainActivity) getActivity()).getPlaybackService();
        }
        return null;
    }
}
