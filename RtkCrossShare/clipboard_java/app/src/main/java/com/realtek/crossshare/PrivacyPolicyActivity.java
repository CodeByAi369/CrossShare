package com.realtek.crossshare;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class PrivacyPolicyActivity extends Activity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy_policy);

        getWindow().setDimAmount(0.6f);
        TextView summaryText = findViewById(R.id.privacy_summary_text);
        Button agreeButton = findViewById(R.id.agree_button);
        TextView declineButton = findViewById(R.id.decline_button);

        String fullText = summaryText.getText().toString();
        SpannableString ss = new SpannableString(fullText);
        addLink(ss, fullText, "《Privacy Policy》");
        summaryText.setText(ss);
        summaryText.setMovementMethod(LinkMovementMethod.getInstance());
        summaryText.setHighlightColor(Color.TRANSPARENT);

        agreeButton.setOnClickListener(v -> {
            getSharedPreferences("prefs", MODE_PRIVATE).edit()
                .putBoolean("is_privacy_policy_accepted", true)
                .apply();
            setResult(RESULT_OK);
            finish();
        });

        declineButton.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finishAffinity();
        });
    }

    private void addLink(SpannableString ss, String full, String target){
        int start = full.lastIndexOf(target);
        if(start==-1) return;
        int end = start + target.length();
        ss.setSpan(new ClickableSpan(){
            @Override public void onClick(@NonNull View widget){
                Intent intent = new Intent(PrivacyPolicyActivity.this, PrivacyPolicyDetailActivity.class);
                intent.putExtra("title", target);
                startActivity(intent);
            }
            @Override public void updateDrawState(@NonNull TextPaint ds){
                ds.setColor(Color.parseColor("#007AFF"));
                ds.setUnderlineText(false);
            }
        }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
