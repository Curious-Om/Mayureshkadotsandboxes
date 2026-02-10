package com.example.mayureshkadotsandboxes;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

/**
 * GameView.java — Custom View that draws the Dots-and-Boxes board
 * and handles all touch input.
 *
 * Responsibilities:
 *   1. Render dots, lines, and filled boxes on a Canvas.
 *   2. Detect which line the user tapped (nearest-line algorithm).
 *   3. Delegate game-state changes to {@link GameBoard}.
 *   4. Notify the hosting Activity via {@link GameListener}.
 *   5. Play a short sound when a box is completed.
 *   6. Animate newly drawn lines for a polished feel.
 *
 * Drawing layers (painted bottom → top):
 *   ① Filled boxes (translucent player colour)
 *   ② Guide lines  (faint dashes showing possible moves)
 *   ③ Drawn lines   (solid, coloured by player)
 *   ④ Dots          (dark circles at every grid intersection)
 */
public class GameView extends View {

    // ───── Game model ─────
    private GameBoard board;

    // ───── Paint objects ─────
    private Paint dotPaint;            // dark circle at each grid intersection
    private Paint lineGhostPaint;      // faint guide for un-drawn lines
    private Paint player1LinePaint;    // solid line colour for Player 1
    private Paint player2LinePaint;    // solid line colour for Player 2
    private Paint player1BoxPaint;     // translucent fill for Player 1 boxes
    private Paint player2BoxPaint;     // translucent fill for Player 2 boxes
    private Paint textPaint;           // "P1" / "P2" labels inside boxes
    private Paint lastLinePaint;       // bright highlight for the most recent line

    // ───── Colour palette ─────
    private static final int PLAYER1_COLOR     = Color.parseColor("#E53935");
    private static final int PLAYER2_COLOR     = Color.parseColor("#1E88E5");
    private static final int PLAYER1_BOX_COLOR = Color.parseColor("#40E53935");
    private static final int PLAYER2_BOX_COLOR = Color.parseColor("#401E88E5");
    private static final int DOT_COLOR         = Color.parseColor("#37474F");
    private static final int LINE_GUIDE_COLOR  = Color.parseColor("#22000000");
    private static final int BG_COLOR          = Color.parseColor("#FAFAFA");

    // ───── Layout metrics (recalculated in onSizeChanged) ─────
    private float cellSize;    // pixel size of one box cell
    private float startX;      // left offset to centre the grid horizontally
    private float startY;      // top  offset to centre the grid vertically
    private float dotRadius;   // radius of each dot circle
    private float lineWidth;   // thickness of drawn lines

    // ───── Line-drawing animation state ─────
    private float lineAnimProgress = 1f;   // 0 → 1 over the animation
    private int   lastLineType = -1;       // 0 = horizontal, 1 = vertical
    private int   lastLineRow  = -1;
    private int   lastLineCol  = -1;

    // ───── Touch detection ─────
    // Maximum distance (in grid units) from a line centre for a tap to register
    private static final float TOUCH_THRESHOLD = 0.45f;

    // ───── Callback interface ─────
    private GameListener listener;

    // ───── Sound ─────
    private ToneGenerator toneGenerator;

    // ═══════════════════════════════════════════
    //  LISTENER INTERFACE
    // ═══════════════════════════════════════════

    /**
     * Callback interface so the hosting Activity can react to
     * score changes, turn changes, and the end of the game.
     */
    public interface GameListener {
        void onScoreChanged(int player1Score, int player2Score);
        void onTurnChanged(int currentPlayer);
        void onGameOver(int player1Score, int player2Score, int winner);
    }

    // ═══════════════════════════════════════════
    //  CONSTRUCTORS  (required for XML inflation)
    // ═══════════════════════════════════════════

    public GameView(Context context) {
        super(context);
        init();
    }

    public GameView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public GameView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    // ═══════════════════════════════════════════
    //  INITIALISATION
    // ═══════════════════════════════════════════

    /**
     * Set up default game board and all Paint objects.
     */
    private void init() {
        // Default 5×5 box grid
        board = new GameBoard(5, 5);

        // Attempt to create a tone generator for the "box completed" beep
        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
        } catch (Exception e) {
            toneGenerator = null;  // gracefully degrade if sound unavailable
        }

        // --- Dot paint ---
        dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor(DOT_COLOR);
        dotPaint.setStyle(Paint.Style.FILL);

        // --- Faint guide lines ---
        lineGhostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lineGhostPaint.setColor(LINE_GUIDE_COLOR);
        lineGhostPaint.setStrokeCap(Paint.Cap.ROUND);

        // --- Player 1 line ---
        player1LinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        player1LinePaint.setColor(PLAYER1_COLOR);
        player1LinePaint.setStrokeCap(Paint.Cap.ROUND);

        // --- Player 2 line ---
        player2LinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        player2LinePaint.setColor(PLAYER2_COLOR);
        player2LinePaint.setStrokeCap(Paint.Cap.ROUND);

        // --- Player 1 box fill (translucent) ---
        player1BoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        player1BoxPaint.setColor(PLAYER1_BOX_COLOR);
        player1BoxPaint.setStyle(Paint.Style.FILL);

        // --- Player 2 box fill (translucent) ---
        player2BoxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        player2BoxPaint.setColor(PLAYER2_BOX_COLOR);
        player2BoxPaint.setStyle(Paint.Style.FILL);

        // --- Text inside boxes ---
        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setStyle(Paint.Style.FILL);

        // --- Highlight effect for the last drawn line ---
        lastLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lastLinePaint.setColor(Color.parseColor("#80FFD600")); // semi-transparent yellow
        lastLinePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    // ═══════════════════════════════════════════
    //  PUBLIC API  (called by MainActivity)
    // ═══════════════════════════════════════════

    /** Register the listener that will receive game events. */
    public void setGameListener(GameListener listener) {
        this.listener = listener;
    }

    /** Start a brand-new game with a different grid size. */
    public void newGame(int rows, int cols) {
        board = new GameBoard(rows, cols);
        clearLastLine();
        // Recalculate layout for the new grid size
        calculateDimensions(getWidth(), getHeight());
        invalidate();
        notifyScoreChanged();
        notifyTurnChanged();
    }

    /** Restart the current game (same grid size). */
    public void restartGame() {
        board.reset();
        clearLastLine();
        invalidate();
        notifyScoreChanged();
        notifyTurnChanged();
    }

    // ═══════════════════════════════════════════
    //  LAYOUT
    // ═══════════════════════════════════════════

    /**
     * Called whenever the view's size changes (including the first layout pass).
     * We recalculate all pixel metrics here.
     */
    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        calculateDimensions(w, h);
    }

    /**
     * Compute cellSize, startX/Y, dotRadius, lineWidth so the grid
     * is centred and fits entirely within the available space.
     */
    private void calculateDimensions(int viewWidth, int viewHeight) {
        if (viewWidth == 0 || viewHeight == 0) return;

        int rows = board.getRows();
        int cols = board.getCols();

        float padding = 40f;
        float availW  = viewWidth  - 2 * padding;
        float availH  = viewHeight - 2 * padding;

        // Choose the cell size so the entire grid fits
        cellSize = Math.min(availW / cols, availH / rows);

        // Centre the grid
        float gridW = cellSize * cols;
        float gridH = cellSize * rows;
        startX = (viewWidth  - gridW) / 2f;
        startY = (viewHeight - gridH) / 2f;

        // Scale decorations proportionally
        dotRadius = cellSize * 0.1f;
        lineWidth = cellSize * 0.08f;

        // Apply sizes to paints
        player1LinePaint.setStrokeWidth(lineWidth);
        player2LinePaint.setStrokeWidth(lineWidth);
        lastLinePaint.setStrokeWidth(lineWidth * 1.6f);
        lineGhostPaint.setStrokeWidth(lineWidth * 0.5f);
        textPaint.setTextSize(cellSize * 0.28f);
    }

    // ═══════════════════════════════════════════
    //  DRAWING
    // ═══════════════════════════════════════════

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(BG_COLOR);

        int rows = board.getRows();
        int cols = board.getCols();

        // Layer 1 — filled boxes
        drawBoxes(canvas, rows, cols);
        // Layer 2 — faint guide lines
        drawGuideLines(canvas, rows, cols);
        // Layer 3 — drawn lines
        drawLines(canvas, rows, cols);
        // Layer 4 — dots (on top of everything)
        drawDots(canvas, rows, cols);
    }

    /** Layer 1: translucent rectangles for completed boxes. */
    private void drawBoxes(Canvas canvas, int rows, int cols) {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int owner = board.getBoxOwner(r, c);
                if (owner == 0) continue;

                float left   = startX + c * cellSize;
                float top    = startY + r * cellSize;
                float right  = left + cellSize;
                float bottom = top + cellSize;

                // Slightly inset for a nicer look
                RectF rect = new RectF(left + 4, top + 4, right - 4, bottom - 4);
                Paint fill = (owner == 1) ? player1BoxPaint : player2BoxPaint;
                canvas.drawRoundRect(rect, 8f, 8f, fill);

                // Label ("P1" or "P2") centred inside the box
                String label = (owner == 1) ? "P1" : "P2";
                textPaint.setColor((owner == 1) ? PLAYER1_COLOR : PLAYER2_COLOR);
                float tx = left + cellSize / 2f;
                float ty = top + cellSize / 2f
                         - (textPaint.ascent() + textPaint.descent()) / 2f;
                canvas.drawText(label, tx, ty, textPaint);
            }
        }
    }

    /** Layer 2: faint lines between every pair of adjacent dots. */
    private void drawGuideLines(Canvas canvas, int rows, int cols) {
        // Horizontal guides
        for (int r = 0; r <= rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!board.isHorizontalLineDrawn(r, c)) {
                    float x1 = startX + c * cellSize + dotRadius;
                    float y  = startY + r * cellSize;
                    float x2 = startX + (c + 1) * cellSize - dotRadius;
                    canvas.drawLine(x1, y, x2, y, lineGhostPaint);
                }
            }
        }
        // Vertical guides
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c <= cols; c++) {
                if (!board.isVerticalLineDrawn(r, c)) {
                    float x  = startX + c * cellSize;
                    float y1 = startY + r * cellSize + dotRadius;
                    float y2 = startY + (r + 1) * cellSize - dotRadius;
                    canvas.drawLine(x, y1, x, y2, lineGhostPaint);
                }
            }
        }
    }

    /** Layer 3: solid, player-coloured lines. */
    private void drawLines(Canvas canvas, int rows, int cols) {
        // Horizontal lines
        for (int r = 0; r <= rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!board.isHorizontalLineDrawn(r, c)) continue;

                float x1 = startX + c * cellSize;
                float y  = startY + r * cellSize;
                float x2 = startX + (c + 1) * cellSize;

                Paint p = (board.getHorizontalLineOwner(r, c) == 1)
                        ? player1LinePaint : player2LinePaint;

                // Animate the most-recently drawn line
                if (lastLineType == 0 && lastLineRow == r
                        && lastLineCol == c && lineAnimProgress < 1f) {
                    float ax2 = x1 + (x2 - x1) * lineAnimProgress;
                    canvas.drawLine(x1, y, ax2, y, lastLinePaint);
                    canvas.drawLine(x1, y, ax2, y, p);
                } else {
                    canvas.drawLine(x1, y, x2, y, p);
                }
            }
        }

        // Vertical lines
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c <= cols; c++) {
                if (!board.isVerticalLineDrawn(r, c)) continue;

                float x  = startX + c * cellSize;
                float y1 = startY + r * cellSize;
                float y2 = startY + (r + 1) * cellSize;

                Paint p = (board.getVerticalLineOwner(r, c) == 1)
                        ? player1LinePaint : player2LinePaint;

                if (lastLineType == 1 && lastLineRow == r
                        && lastLineCol == c && lineAnimProgress < 1f) {
                    float ay2 = y1 + (y2 - y1) * lineAnimProgress;
                    canvas.drawLine(x, y1, x, ay2, lastLinePaint);
                    canvas.drawLine(x, y1, x, ay2, p);
                } else {
                    canvas.drawLine(x, y1, x, y2, p);
                }
            }
        }
    }

    /** Layer 4: dark dots at every grid intersection. */
    private void drawDots(Canvas canvas, int rows, int cols) {
        for (int r = 0; r <= rows; r++) {
            for (int c = 0; c <= cols; c++) {
                float cx = startX + c * cellSize;
                float cy = startY + r * cellSize;
                canvas.drawCircle(cx, cy, dotRadius, dotPaint);
            }
        }
    }

    // ═══════════════════════════════════════════
    //  TOUCH HANDLING
    // ═══════════════════════════════════════════

    /**
     * When the user taps the board we:
     *   1. Convert the pixel coordinates to grid coordinates.
     *   2. Find the nearest un-drawn line (brute-force — fast for ≤ 6×6).
     *   3. Tell the GameBoard to draw it.
     *   4. Start the line animation.
     *   5. Notify listeners of any state changes.
     */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_DOWN) return true;
        if (board.isGameOver()) return true;

        // Convert touch point to grid coordinates
        float gridX = (event.getX() - startX) / cellSize;
        float gridY = (event.getY() - startY) / cellSize;

        handleTap(gridX, gridY);
        return true;
    }

    /**
     * Brute-force nearest-line search.
     *
     * For every un-drawn line we compute the Euclidean distance
     * from its centre (in grid units) to the tap point.  The closest
     * line within {@link #TOUCH_THRESHOLD} is selected.
     *
     * With a 6×6 grid there are at most 84 lines — this loop
     * runs in < 0.01 ms, so no optimisation is needed.
     */
    private void handleTap(float gridX, float gridY) {
        int rows = board.getRows();
        int cols = board.getCols();

        float bestDist = Float.MAX_VALUE;
        int   bestType = -1;   // 0 = horizontal, 1 = vertical
        int   bestRow  = -1;
        int   bestCol  = -1;

        // --- Search horizontal lines ---
        for (int r = 0; r <= rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (board.isHorizontalLineDrawn(r, c)) continue;
                // Centre of this line in grid units
                float cx = c + 0.5f;
                float cy = r;
                float d  = dist(gridX, gridY, cx, cy);
                if (d < bestDist) { bestDist = d; bestType = 0; bestRow = r; bestCol = c; }
            }
        }

        // --- Search vertical lines ---
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c <= cols; c++) {
                if (board.isVerticalLineDrawn(r, c)) continue;
                float cx = c;
                float cy = r + 0.5f;
                float d  = dist(gridX, gridY, cx, cy);
                if (d < bestDist) { bestDist = d; bestType = 1; bestRow = r; bestCol = c; }
            }
        }

        // Ignore taps that are too far from any line
        if (bestDist > TOUCH_THRESHOLD || bestType == -1) return;

        // --- Draw the line on the model ---
        int boxesCompleted;
        if (bestType == 0) {
            boxesCompleted = board.drawHorizontalLine(bestRow, bestCol);
        } else {
            boxesCompleted = board.drawVerticalLine(bestRow, bestCol);
        }

        if (boxesCompleted < 0) return;  // should not happen, but be safe

        // --- Animate the new line ---
        lastLineType = bestType;
        lastLineRow  = bestRow;
        lastLineCol  = bestCol;
        animateLineDrawing();

        // --- Sound feedback on box completion ---
        if (boxesCompleted > 0) {
            playBoxCompletedSound();
        }

        // --- Notify activity ---
        notifyScoreChanged();
        if (board.isGameOver()) {
            notifyGameOver();
        } else {
            notifyTurnChanged();
        }
    }

    // ═══════════════════════════════════════════
    //  ANIMATION
    // ═══════════════════════════════════════════

    /**
     * Run a short 200 ms animation that "grows" the most recent
     * line from 0 % to 100 % length.
     */
    private void animateLineDrawing() {
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(200);
        anim.setInterpolator(new AccelerateDecelerateInterpolator());
        anim.addUpdateListener(a -> {
            lineAnimProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        lineAnimProgress = 0f;
        anim.start();
    }

    // ═══════════════════════════════════════════
    //  SOUND
    // ═══════════════════════════════════════════

    /** Short beep when a box is completed. */
    private void playBoxCompletedSound() {
        if (toneGenerator != null) {
            try {
                toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 150);
            } catch (Exception ignored) { }
        }
    }

    // ═══════════════════════════════════════════
    //  HELPERS
    // ═══════════════════════════════════════════

    /** Euclidean distance between two 2-D points. */
    private static float dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Reset animation tracking. */
    private void clearLastLine() {
        lastLineType = -1;
        lastLineRow  = -1;
        lastLineCol  = -1;
        lineAnimProgress = 1f;
    }

    // ═══════════════════════════════════════════
    //  LISTENER NOTIFICATIONS
    // ═══════════════════════════════════════════

    private void notifyScoreChanged() {
        if (listener != null)
            listener.onScoreChanged(board.getPlayer1Score(), board.getPlayer2Score());
    }

    private void notifyTurnChanged() {
        if (listener != null)
            listener.onTurnChanged(board.getCurrentPlayer());
    }

    private void notifyGameOver() {
        if (listener != null)
            listener.onGameOver(board.getPlayer1Score(),
                                board.getPlayer2Score(),
                                board.getWinner());
    }

    // ═══════════════════════════════════════════
    //  LIFECYCLE
    // ═══════════════════════════════════════════

    /** Release the tone generator when the view is removed. */
    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
    }
}
