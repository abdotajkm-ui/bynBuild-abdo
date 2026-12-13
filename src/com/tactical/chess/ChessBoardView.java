package com.tactical.chess;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

public class ChessBoardView extends View {

    public interface OnMoveListener {
        void onMoveExecuted(int fromRow, int fromCol, int toRow, int toCol);
    }

    private ChessEngine engine;
    private OnMoveListener moveListener;

    private int selectedRow = -1;
    private int selectedCol = -1;
    private List<ChessEngine.Move> legalMoves = new ArrayList<ChessEngine.Move>();

    private boolean boardFlipped = false;
    private ChessEngine.PieceColor allowedColor = null; // null = أي لون (لعب محلي)

    private Paint lightSquarePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint darkSquarePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint selectedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint moveDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint captureRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint whiteFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint whiteStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint blackFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint blackStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ChessBoardView(Context context, ChessEngine engine) {
        super(context);
        this.engine = engine;
        initPaints();
    }

    private void initPaints() {
        lightSquarePaint.setColor(Color.parseColor("#D1E8E2"));
        darkSquarePaint.setColor(Color.parseColor("#3B4D48"));

        selectedPaint.setColor(Color.parseColor("#88FFB703"));
        moveDotPaint.setColor(Color.parseColor("#AA00B7C2"));

        captureRingPaint.setColor(Color.parseColor("#CCE63946"));
        captureRingPaint.setStyle(Paint.Style.STROKE);
        captureRingPaint.setStrokeWidth(6f);

        whiteFillPaint.setColor(Color.parseColor("#F8F9FA"));
        whiteFillPaint.setStyle(Paint.Style.FILL);
        whiteStrokePaint.setColor(Color.parseColor("#1B262C"));
        whiteStrokePaint.setStyle(Paint.Style.STROKE);
        whiteStrokePaint.setStrokeWidth(3.5f);

        blackFillPaint.setColor(Color.parseColor("#1B1F23"));
        blackFillPaint.setStyle(Paint.Style.FILL);
        blackStrokePaint.setColor(Color.parseColor("#FFB703"));
        blackStrokePaint.setStyle(Paint.Style.STROKE);
        blackStrokePaint.setStrokeWidth(3f);

        labelPaint.setTextSize(20f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setFakeBoldText(true);
    }

    public void setOnMoveListener(OnMoveListener listener) {
        this.moveListener = listener;
    }

    public void setBoardFlipped(boolean flipped) {
        this.boardFlipped = flipped;
        invalidate();
    }

    public void setAllowedColor(ChessEngine.PieceColor color) {
        this.allowedColor = color;
    }

    public void clearSelection() {
        selectedRow = -1;
        selectedCol = -1;
        legalMoves.clear();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int size = Math.min(w, h);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cellSize = getWidth() / 8f;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int drawR = boardFlipped ? (7 - r) : r;
                int drawC = boardFlipped ? (7 - c) : c;

                float left = drawC * cellSize;
                float top = drawR * cellSize;

                boolean isLight = (r + c) % 2 == 0;
                canvas.drawRect(left, top, left + cellSize, top + cellSize,
                        isLight ? lightSquarePaint : darkSquarePaint);

                if (r == selectedRow && c == selectedCol) {
                    canvas.drawRect(left, top, left + cellSize, top + cellSize, selectedPaint);
                }

                ChessEngine.Piece piece = engine.getPiece(r, c);
                if (piece != null) {
                    drawCustomPiece(canvas, piece, left, top, cellSize);
                }
            }
        }

        // رسم نقاط الحركات القانونية
        for (ChessEngine.Move m : legalMoves) {
            int drawR = boardFlipped ? (7 - m.toRow) : m.toRow;
            int drawC = boardFlipped ? (7 - m.toCol) : m.toCol;
            float cx = (drawC + 0.5f) * cellSize;
            float cy = (drawR + 0.5f) * cellSize;

            if (engine.getPiece(m.toRow, m.toCol) != null) {
                canvas.drawCircle(cx, cy, cellSize * 0.40f, captureRingPaint);
            } else {
                canvas.drawCircle(cx, cy, cellSize * 0.16f, moveDotPaint);
            }
        }
    }

    private void drawCustomPiece(Canvas canvas, ChessEngine.Piece piece, float left, float top, float s) {
        Paint fill = (piece.color == ChessEngine.PieceColor.WHITE) ? whiteFillPaint : blackFillPaint;
        Paint stroke = (piece.color == ChessEngine.PieceColor.WHITE) ? whiteStrokePaint : blackStrokePaint;
        float cx = left + s * 0.5f;
        float cy = top + s * 0.5f;

        Path path = new Path();

        switch (piece.type) {
            case PAWN:
                // شكل سلاح (بندقية هجومية تكتيكية)
                path.moveTo(left + s * 0.14f, top + s * 0.58f);
                path.lineTo(left + s * 0.28f, top + s * 0.48f);
                path.lineTo(left + s * 0.65f, top + s * 0.48f);
                path.lineTo(left + s * 0.65f, top + s * 0.43f);
                path.lineTo(left + s * 0.88f, top + s * 0.43f); // السبطانة
                path.lineTo(left + s * 0.88f, top + s * 0.50f);
                path.lineTo(left + s * 0.62f, top + s * 0.52f);
                path.lineTo(left + s * 0.56f, top + s * 0.74f); // المخزن
                path.lineTo(left + s * 0.47f, top + s * 0.74f);
                path.lineTo(left + s * 0.50f, top + s * 0.56f);
                path.lineTo(left + s * 0.38f, top + s * 0.56f);
                path.lineTo(left + s * 0.34f, top + s * 0.70f); // المقبض
                path.lineTo(left + s * 0.26f, top + s * 0.70f);
                path.lineTo(left + s * 0.28f, top + s * 0.58f);
                path.lineTo(left + s * 0.14f, top + s * 0.65f); // الأخمص
                path.close();
                // منظار صغير أعلى السلاح
                path.addRect(left + s * 0.40f, top + s * 0.39f, left + s * 0.56f, top + s * 0.46f, Path.Direction.CW);
                break;

            case KING:
                // شكل طائرة مقاتلة (الملك)
                path.moveTo(cx, top + s * 0.12f); // مقدمة الطائرة
                path.lineTo(left + s * 0.58f, top + s * 0.34f);
                path.lineTo(left + s * 0.88f, top + s * 0.56f); // الجناح الأيمن
                path.lineTo(left + s * 0.88f, top + s * 0.65f);
                path.lineTo(left + s * 0.57f, top + s * 0.58f);
                path.lineTo(left + s * 0.56f, top + s * 0.76f);
                path.lineTo(left + s * 0.70f, top + s * 0.86f); // الذيل الأيمن
                path.lineTo(left + s * 0.54f, top + s * 0.86f);
                path.lineTo(cx, top + s * 0.80f);
                path.lineTo(left + s * 0.46f, top + s * 0.86f);
                path.lineTo(left + s * 0.30f, top + s * 0.86f); // الذيل الأيسر
                path.lineTo(left + s * 0.44f, top + s * 0.76f);
                path.lineTo(left + s * 0.43f, top + s * 0.58f);
                path.lineTo(left + s * 0.12f, top + s * 0.65f); // الجناح الأيسر
                path.lineTo(left + s * 0.12f, top + s * 0.56f);
                path.lineTo(left + s * 0.42f, top + s * 0.34f);
                path.close();
                break;

            case ROOK:
                // شكل سفينة حربية (القلعة)
                // بدن السفينة
                path.moveTo(left + s * 0.14f, top + s * 0.64f);
                path.lineTo(left + s * 0.86f, top + s * 0.64f);
                path.lineTo(left + s * 0.76f, top + s * 0.82f);
                path.lineTo(left + s * 0.24f, top + s * 0.82f);
                path.close();
                // برج القيادة
                path.addRect(left + s * 0.34f, top + s * 0.44f, left + s * 0.66f, top + s * 0.64f, Path.Direction.CW);
                // المدفع والرادار
                path.addRect(left + s * 0.46f, top + s * 0.24f, left + s * 0.54f, top + s * 0.44f, Path.Direction.CW);
                path.addRect(left + s * 0.66f, top + s * 0.52f, left + s * 0.82f, top + s * 0.58f, Path.Direction.CW);
                break;

            case QUEEN:
                // تاج قيادي مميز للوزير
                path.moveTo(left + s * 0.20f, top + s * 0.78f);
                path.lineTo(left + s * 0.80f, top + s * 0.78f);
                path.lineTo(left + s * 0.84f, top + s * 0.34f);
                path.lineTo(left + s * 0.65f, top + s * 0.54f);
                path.lineTo(cx, top + s * 0.22f);
                path.lineTo(left + s * 0.35f, top + s * 0.54f);
                path.lineTo(left + s * 0.16f, top + s * 0.34f);
                path.close();
                break;

            case BISHOP:
                // رأس صاروخي تكتيكي للفيل
                path.moveTo(cx, top + s * 0.16f);
                path.lineTo(left + s * 0.66f, top + s * 0.44f);
                path.lineTo(left + s * 0.60f, top + s * 0.72f);
                path.lineTo(left + s * 0.72f, top + s * 0.82f);
                path.lineTo(left + s * 0.28f, top + s * 0.82f);
                path.lineTo(left + s * 0.40f, top + s * 0.72f);
                path.lineTo(left + s * 0.34f, top + s * 0.44f);
                path.close();
                break;

            case KNIGHT:
                // فارس / مدرعة
                path.moveTo(left + s * 0.28f, top + s * 0.80f);
                path.lineTo(left + s * 0.72f, top + s * 0.80f);
                path.lineTo(left + s * 0.68f, top + s * 0.40f);
                path.lineTo(left + s * 0.48f, top + s * 0.18f);
                path.lineTo(left + s * 0.24f, top + s * 0.42f);
                path.lineTo(left + s * 0.38f, top + s * 0.52f);
                path.lineTo(left + s * 0.32f, top + s * 0.70f);
                path.close();
                break;
        }

        canvas.drawPath(path, fill);
        canvas.drawPath(path, stroke);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_DOWN) return true;
        if (engine.isGameOver()) return true;

        if (allowedColor != null && engine.getCurrentTurn() != allowedColor) {
            return true;
        }

        float cellSize = getWidth() / 8f;
        int rawC = (int) (event.getX() / cellSize);
        int rawR = (int) (event.getY() / cellSize);
        if (rawR < 0 || rawR >= 8 || rawC < 0 || rawC >= 8) return true;

        int r = boardFlipped ? (7 - rawR) : rawR;
        int c = boardFlipped ? (7 - rawC) : rawC;

        // التحقق هل الضغطة هي تنفيذ حركة قانونية
        if (selectedRow != -1) {
            for (ChessEngine.Move m : legalMoves) {
                if (m.toRow == r && m.toCol == c) {
                    int fromR = selectedRow;
                    int fromC = selectedCol;
                    clearSelection();
                    if (engine.makeMove(fromR, fromC, r, c)) {
                        invalidate();
                        if (moveListener != null) {
                            moveListener.onMoveExecuted(fromR, fromC, r, c);
                        }
                    }
                    return true;
                }
            }
        }

        // تحديد قطعة جديدة
        ChessEngine.Piece clicked = engine.getPiece(r, c);
        if (clicked != null && clicked.color == engine.getCurrentTurn() &&
                (allowedColor == null || clicked.color == allowedColor)) {
            selectedRow = r;
            selectedCol = c;
            legalMoves = engine.getLegalMoves(r, c);
        } else {
            clearSelection();
        }
        invalidate();
        return true;
    }
}
