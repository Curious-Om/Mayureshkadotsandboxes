package com.example.mayureshkadotsandboxes;

/**
 * GameBoard.java — Model class for the Dots and Boxes game.
 *
 * This class manages ALL game state:
 *   • The grid of dots and the lines between them
 *   • Which player drew each line
 *   • Which player owns each completed box
 *   • Scores and turn management
 *
 * ──────────────────────────────────────────────
 *  COORDINATE SYSTEM
 * ──────────────────────────────────────────────
 *  • Dots sit at integer coordinates (col, row).
 *  • For a grid of  rows × cols  BOXES we have
 *       (rows+1) × (cols+1)  DOTS.
 *  • horizontalLines[r][c] = line from dot(r,c) → dot(r,c+1)
 *  • verticalLines[r][c]   = line from dot(r,c) → dot(r+1,c)
 *
 *  Example for a 2×2 box grid (3×3 dots):
 *
 *     (0,0)──h[0][0]──(0,1)──h[0][1]──(0,2)
 *       |                |                |
 *    v[0][0]  box[0][0] v[0][1] box[0][1] v[0][2]
 *       |                |                |
 *     (1,0)──h[1][0]──(1,1)──h[1][1]──(1,2)
 *       |                |                |
 *    v[1][0]  box[1][0] v[1][1] box[1][1] v[1][2]
 *       |                |                |
 *     (2,0)──h[2][0]──(2,1)──h[2][1]──(2,2)
 * ──────────────────────────────────────────────
 */
public class GameBoard {

    // ───── Grid dimensions (number of BOXES, not dots) ─────
    private int rows;
    private int cols;

    // ───── Line state arrays ─────
    // true = a line has been drawn at that position
    private boolean[][] horizontalLines;   // size: [rows+1][cols]
    private boolean[][] verticalLines;     // size: [rows][cols+1]

    // Which player drew each line (0 = none, 1 = Player 1, 2 = Player 2)
    private int[][] horizontalLineOwner;
    private int[][] verticalLineOwner;

    // ───── Box ownership ─────
    // 0 = unclaimed, 1 = Player 1, 2 = Player 2
    private int[][] boxOwner;

    // ───── Scores ─────
    private int player1Score;
    private int player2Score;

    // ───── Turn management ─────
    private int currentPlayer;  // 1 or 2

    // ───── Progress tracking ─────
    private int totalLines;     // total possible lines on the board
    private int drawnLines;     // lines drawn so far

    // ═══════════════════════════════════════════
    //  CONSTRUCTOR
    // ═══════════════════════════════════════════

    /**
     * Create a new game board.
     *
     * @param rows Number of box rows  (e.g. 5 for a 5×5 grid)
     * @param cols Number of box columns
     */
    public GameBoard(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        reset();
    }

    // ═══════════════════════════════════════════
    //  RESET / NEW GAME
    // ═══════════════════════════════════════════

    /**
     * Reset every part of the game back to the starting state.
     * Called at construction and when the player restarts.
     */
    public void reset() {
        // Allocate fresh arrays (all default to false / 0)
        horizontalLines     = new boolean[rows + 1][cols];
        verticalLines       = new boolean[rows][cols + 1];
        horizontalLineOwner = new int[rows + 1][cols];
        verticalLineOwner   = new int[rows][cols + 1];
        boxOwner            = new int[rows][cols];

        player1Score  = 0;
        player2Score  = 0;
        currentPlayer = 1;           // Player 1 always starts
        drawnLines    = 0;

        // Total lines = horizontal lines + vertical lines
        //   horizontal: (rows+1) rows  ×  cols lines each
        //   vertical:   rows rows      ×  (cols+1) lines each
        totalLines = (rows + 1) * cols + rows * (cols + 1);
    }

    // ═══════════════════════════════════════════
    //  DRAWING LINES
    // ═══════════════════════════════════════════

    /**
     * Attempt to draw a HORIZONTAL line.
     *
     * @param row Dot row index   (0 … rows)
     * @param col Dot column index (0 … cols-1)
     * @return Number of boxes completed (0, 1, or 2), or -1 if invalid/duplicate
     */
    public int drawHorizontalLine(int row, int col) {
        // --- Bounds check ---
        if (row < 0 || row > rows || col < 0 || col >= cols) return -1;

        // --- Duplicate check ---
        if (horizontalLines[row][col]) return -1;

        // Mark the line as drawn
        horizontalLines[row][col] = true;
        horizontalLineOwner[row][col] = currentPlayer;
        drawnLines++;

        // --- Check adjacent boxes for completion ---
        int boxesCompleted = 0;

        // Box ABOVE this line is at grid position (row-1, col)
        if (row > 0 && checkAndClaimBox(row - 1, col)) {
            boxesCompleted++;
        }

        // Box BELOW this line is at grid position (row, col)
        if (row < rows && checkAndClaimBox(row, col)) {
            boxesCompleted++;
        }

        // Update score and turn
        handlePostMove(boxesCompleted);
        return boxesCompleted;
    }

    /**
     * Attempt to draw a VERTICAL line.
     *
     * @param row Dot row index   (0 … rows-1)
     * @param col Dot column index (0 … cols)
     * @return Number of boxes completed (0, 1, or 2), or -1 if invalid/duplicate
     */
    public int drawVerticalLine(int row, int col) {
        // --- Bounds check ---
        if (row < 0 || row >= rows || col < 0 || col > cols) return -1;

        // --- Duplicate check ---
        if (verticalLines[row][col]) return -1;

        // Mark the line as drawn
        verticalLines[row][col] = true;
        verticalLineOwner[row][col] = currentPlayer;
        drawnLines++;

        // --- Check adjacent boxes for completion ---
        int boxesCompleted = 0;

        // Box to the LEFT is at grid position (row, col-1)
        if (col > 0 && checkAndClaimBox(row, col - 1)) {
            boxesCompleted++;
        }

        // Box to the RIGHT is at grid position (row, col)
        if (col < cols && checkAndClaimBox(row, col)) {
            boxesCompleted++;
        }

        // Update score and turn
        handlePostMove(boxesCompleted);
        return boxesCompleted;
    }

    // ═══════════════════════════════════════════
    //  BOX COMPLETION DETECTION  ★ KEY LOGIC ★
    // ═══════════════════════════════════════════

    /**
     * Check whether the box at (row, col) is fully enclosed and, if so,
     * claim it for the current player.
     *
     * A box is defined by FOUR lines:
     *
     *     horizontalLines[row][col]      ← TOP edge
     *     horizontalLines[row+1][col]    ← BOTTOM edge
     *     verticalLines[row][col]        ← LEFT edge
     *     verticalLines[row][col+1]      ← RIGHT edge
     *
     * The box is complete when ALL FOUR are drawn.
     *
     * We only call this method for boxes that are adjacent to the
     * line that was just drawn, so at most two boxes are checked
     * per move (one on each side of the new line).
     *
     * @return true if the box was just completed
     */
    private boolean checkAndClaimBox(int row, int col) {
        // Skip boxes that are already claimed
        if (boxOwner[row][col] != 0) return false;

        boolean top    = horizontalLines[row][col];
        boolean bottom = horizontalLines[row + 1][col];
        boolean left   = verticalLines[row][col];
        boolean right  = verticalLines[row][col + 1];

        if (top && bottom && left && right) {
            // All four sides present → claim the box
            boxOwner[row][col] = currentPlayer;
            return true;
        }
        return false;
    }

    // ═══════════════════════════════════════════
    //  SCORE & TURN MANAGEMENT
    // ═══════════════════════════════════════════

    /**
     * After a move, award points and decide whose turn it is.
     *
     * RULE: if the player completed at least one box, they get
     *       another turn.  Otherwise the turn passes to the opponent.
     */
    private void handlePostMove(int boxesCompleted) {
        if (boxesCompleted > 0) {
            // Award points
            if (currentPlayer == 1) {
                player1Score += boxesCompleted;
            } else {
                player2Score += boxesCompleted;
            }
            // Same player continues (no turn switch)
        } else {
            // No box completed — switch player
            currentPlayer = (currentPlayer == 1) ? 2 : 1;
        }
    }

    // ═══════════════════════════════════════════
    //  GAME STATE QUERIES
    // ═══════════════════════════════════════════

    /** @return true when every possible line has been drawn */
    public boolean isGameOver() {
        return drawnLines >= totalLines;
    }

    /**
     * @return 1 if Player 1 wins, 2 if Player 2 wins, 0 for a draw.
     *         Only meaningful when {@link #isGameOver()} is true.
     */
    public int getWinner() {
        if (player1Score > player2Score) return 1;
        if (player2Score > player1Score) return 2;
        return 0;
    }

    // ───── Simple getters used by GameView for drawing ─────

    public int getRows()         { return rows; }
    public int getCols()         { return cols; }
    public int getCurrentPlayer(){ return currentPlayer; }
    public int getPlayer1Score() { return player1Score; }
    public int getPlayer2Score() { return player2Score; }
    public int getTotalLines()   { return totalLines; }
    public int getDrawnLines()   { return drawnLines; }

    public boolean isHorizontalLineDrawn(int row, int col) {
        return horizontalLines[row][col];
    }

    public boolean isVerticalLineDrawn(int row, int col) {
        return verticalLines[row][col];
    }

    public int getHorizontalLineOwner(int row, int col) {
        return horizontalLineOwner[row][col];
    }

    public int getVerticalLineOwner(int row, int col) {
        return verticalLineOwner[row][col];
    }

    public int getBoxOwner(int row, int col) {
        return boxOwner[row][col];
    }
}
