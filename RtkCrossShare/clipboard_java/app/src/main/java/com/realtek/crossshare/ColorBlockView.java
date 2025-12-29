package com.realtek.crossshare;


import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class ColorBlockView extends View {
    private int index = 0;
    private Paint paint0,paint1, paintBitOn, paintBitOff;
    public ColorBlockView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint0 = new Paint();
        paint0.setColor(android.graphics.Color.rgb(243,255,248)); // block0 RGB(243,255,248)
        paint1 = new Paint();
        paint1.setColor(android.graphics.Color.rgb(250,245,255)); // block1 RGB(250,245,255)

        paintBitOn = new Paint();
        paintBitOn.setColor(android.graphics.Color.rgb(250, 245, 255));

        paintBitOff = new Paint();
        paintBitOff.setColor(android.graphics.Color.rgb(243, 255, 248));
    }

    public void setIndex(int idx) {
        this.index = idx;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int blockWidth = 10, blockHeight = 20, gap = 10;
        int centerX = getWidth() / 2;
        int centerY = getHeight() / 2;
        int offsetLeft = 30;
        int offsetRight = 30;
        //
        int blockY = centerY - blockHeight / 2;
        int leftBlock1X = centerX - offsetLeft - blockWidth - gap - blockWidth;
        int leftBlock0X = leftBlock1X + blockWidth + gap;
        canvas.drawRect(leftBlock0X, blockY, leftBlock0X+blockWidth, blockY+blockHeight, paint0); // block0
        canvas.drawRect(leftBlock1X, blockY, leftBlock1X+blockWidth, blockY+blockHeight, paint1); // block1


        int rightStartX = centerX + offsetRight;

        for (int i = 0; i < 8; ++i) {
            int bit = ((index >> (7 - i)) & 1); 
            
            Paint bitPaint = (bit == 1) ? paintBitOn : paintBitOff;

            int x = rightStartX + i * (blockWidth + gap);
            canvas.drawRect(x, blockY, x + blockWidth, blockY + blockHeight, bitPaint);
        }
    }
    
}