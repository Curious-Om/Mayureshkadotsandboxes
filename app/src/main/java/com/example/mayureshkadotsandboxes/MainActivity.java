package com.example.mayureshkadotsandboxes;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * MainActivity.java — The main (and only) Activity of the app.
 *
 * Responsibilities:
 *   • Inflate the layout and wire up UI elements.
 *   • Listen to game events from {@link GameView} and update the
 *     score / turn indicators accordingly.
 *   • Show a dialog when the game is over.
 *   • Let the user restart or change the grid size.
 */
public class MainActivity extends AppCompatActivity implements GameView.GameListener {

    // ───── UI references ─────
    private GameView gameView;
    private TextView player1ScoreText;
    private TextView player2ScoreText;
    private TextView turnText;
    private TextView player1Label;
    private TextView player2Label;
    private Button   restartButton;
    private Spinner  gridSizeSpinner;

    // ───── Grid-size options ─────
    private final int[][] gridSizes = { {3, 3}, {4, 4}, {5, 5}, {6, 6} };
    private int currentSizeIndex = 2;   // default = 5×5

    // ═══════════════════════════════════════════
    //  LIFECYCLE
    // ═══════════════════════════════════════════

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Enable edge-to-edge rendering (status bar / nav bar transparency)
        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_main);

        // Handle window insets so content isn't hidden behind system bars
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // ── Find views ──
        gameView         = findViewById(R.id.gameView);
        player1ScoreText = findViewById(R.id.player1Score);
        player2ScoreText = findViewById(R.id.player2Score);
        turnText         = findViewById(R.id.turnText);
        player1Label     = findViewById(R.id.player1Label);
        player2Label     = findViewById(R.id.player2Label);
        restartButton    = findViewById(R.id.restartButton);
        gridSizeSpinner  = findViewById(R.id.gridSizeSpinner);

        // ── Wire up game listener ──
        gameView.setGameListener(this);

        // ── Restart button ──
        restartButton.setOnClickListener(v -> gameView.restartGame());

        // ── Grid-size spinner ──
        setupGridSizeSpinner();

        // ── Set initial display ──
        updateScoreDisplay(0, 0);
        updateTurnDisplay(1);
    }

    // ═══════════════════════════════════════════
    //  GRID-SIZE SPINNER SETUP
    // ═══════════════════════════════════════════

    /**
     * Populate the spinner with grid-size options (3×3 … 6×6).
     * When the user picks a new size, a fresh game is started.
     */
    private void setupGridSizeSpinner() {
        String[] labels = { "3 × 3", "4 × 4", "5 × 5", "6 × 6" };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

        gridSizeSpinner.setAdapter(adapter);
        gridSizeSpinner.setSelection(currentSizeIndex);

        gridSizeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view,
                                       int position, long id) {
                if (position != currentSizeIndex) {
                    currentSizeIndex = position;
                    gameView.newGame(gridSizes[position][0],
                                     gridSizes[position][1]);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    // ═══════════════════════════════════════════
    //  GAME LISTENER CALLBACKS
    // ═══════════════════════════════════════════

    @Override
    public void onScoreChanged(int player1Score, int player2Score) {
        updateScoreDisplay(player1Score, player2Score);
    }

    @Override
    public void onTurnChanged(int currentPlayer) {
        updateTurnDisplay(currentPlayer);
    }

    @Override
    public void onGameOver(int player1Score, int player2Score, int winner) {
        updateScoreDisplay(player1Score, player2Score);
        showGameOverDialog(player1Score, player2Score, winner);
    }

    // ═══════════════════════════════════════════
    //  UI HELPERS
    // ═══════════════════════════════════════════

    /** Update the score numbers shown above the board. */
    private void updateScoreDisplay(int p1, int p2) {
        player1ScoreText.setText(String.valueOf(p1));
        player2ScoreText.setText(String.valueOf(p2));
    }

    /** Highlight the active player and update the turn banner. */
    private void updateTurnDisplay(int currentPlayer) {
        if (currentPlayer == 1) {
            turnText.setText("Player 1's Turn");
            turnText.setTextColor(getResources().getColor(R.color.player1Color, getTheme()));
            player1Label.setAlpha(1.0f);
            player2Label.setAlpha(0.5f);
        } else {
            turnText.setText("Player 2's Turn");
            turnText.setTextColor(getResources().getColor(R.color.player2Color, getTheme()));
            player1Label.setAlpha(0.5f);
            player2Label.setAlpha(1.0f);
        }
    }

    // ═══════════════════════════════════════════
    //  GAME-OVER DIALOG
    // ═══════════════════════════════════════════

    /**
     * Show a dialog announcing the winner (or a draw).
     * The user can choose to play again or dismiss.
     */
    private void showGameOverDialog(int p1, int p2, int winner) {
        String title;
        String message;

        if (winner == 1) {
            title   = "Player 1 Wins!";
            message = "Final Score:\n\n"
                    + "Player 1 (Red):  " + p1 + " boxes\n"
                    + "Player 2 (Blue): " + p2 + " boxes\n\n"
                    + "Congratulations Player 1!";
        } else if (winner == 2) {
            title   = "Player 2 Wins!";
            message = "Final Score:\n\n"
                    + "Player 1 (Red):  " + p1 + " boxes\n"
                    + "Player 2 (Blue): " + p2 + " boxes\n\n"
                    + "Congratulations Player 2!";
        } else {
            title   = "It's a Draw!";
            message = "Final Score:\n\n"
                    + "Player 1 (Red):  " + p1 + " boxes\n"
                    + "Player 2 (Blue): " + p2 + " boxes\n\n"
                    + "Great game — both players tied!";
        }

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Play Again", (d, w) -> gameView.restartGame())
                .setNegativeButton("Close", null)
                .setCancelable(false)
                .show();
    }
}