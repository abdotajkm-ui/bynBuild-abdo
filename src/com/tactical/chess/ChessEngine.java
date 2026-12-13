package com.tactical.chess;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ChessEngine {

    public enum PieceType {
        PAWN,   // جندي -> سلاح
        ROOK,   // قلعة -> سفينة
        KNIGHT, // حصان
        BISHOP, // فيل
        QUEEN,  // وزير
        KING    // ملك -> طائرة
    }

    public enum PieceColor {
        WHITE, BLACK
    }

    public static class Piece {
        public PieceType type;
        public PieceColor color;

        public Piece(PieceType type, PieceColor color) {
            this.type = type;
            this.color = color;
        }

        public Piece copy() {
            return new Piece(this.type, this.color);
        }
    }

    public static class Move {
        public int fromRow, fromCol, toRow, toCol;

        public Move(int fromRow, int fromCol, int toRow, int toCol) {
            this.fromRow = fromRow;
            this.fromCol = fromCol;
            this.toRow = toRow;
            this.toCol = toCol;
        }
    }

    private Piece[][] board = new Piece[8][8];
    private PieceColor currentTurn = PieceColor.WHITE;
    private boolean gameOver = false;
    private String statusText = "دور الأبيض";

    public ChessEngine() {
        resetBoard();
    }

    public void resetBoard() {
        board = new Piece[8][8];
        currentTurn = PieceColor.WHITE;
        gameOver = false;
        statusText = "دور الأبيض";

        // الصف الخلفي للأسود (صف 0)
        board[0][0] = new Piece(PieceType.ROOK, PieceColor.BLACK);
        board[0][1] = new Piece(PieceType.KNIGHT, PieceColor.BLACK);
        board[0][2] = new Piece(PieceType.BISHOP, PieceColor.BLACK);
        board[0][3] = new Piece(PieceType.QUEEN, PieceColor.BLACK);
        board[0][4] = new Piece(PieceType.KING, PieceColor.BLACK);
        board[0][5] = new Piece(PieceType.BISHOP, PieceColor.BLACK);
        board[0][6] = new Piece(PieceType.KNIGHT, PieceColor.BLACK);
        board[0][7] = new Piece(PieceType.ROOK, PieceColor.BLACK);
        for (int c = 0; c < 8; c++) {
            board[1][c] = new Piece(PieceType.PAWN, PieceColor.BLACK);
        }

        // الصف الخلفي للأبيض (صف 7)
        board[7][0] = new Piece(PieceType.ROOK, PieceColor.WHITE);
        board[7][1] = new Piece(PieceType.KNIGHT, PieceColor.WHITE);
        board[7][2] = new Piece(PieceType.BISHOP, PieceColor.WHITE);
        board[7][3] = new Piece(PieceType.QUEEN, PieceColor.WHITE);
        board[7][4] = new Piece(PieceType.KING, PieceColor.WHITE);
        board[7][5] = new Piece(PieceType.BISHOP, PieceColor.WHITE);
        board[7][6] = new Piece(PieceType.KNIGHT, PieceColor.WHITE);
        board[7][7] = new Piece(PieceType.ROOK, PieceColor.WHITE);
        for (int c = 0; c < 8; c++) {
            board[6][c] = new Piece(PieceType.PAWN, PieceColor.WHITE);
        }
    }

    public Piece getPiece(int row, int col) {
        if (row < 0 || row >= 8 || col < 0 || col >= 8) return null;
        return board[row][col];
    }

    public PieceColor getCurrentTurn() {
        return currentTurn;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public String getStatusText() {
        return statusText;
    }

    public boolean makeMove(int r1, int c1, int r2, int c2) {
        if (gameOver) return false;
        Piece p = getPiece(r1, c1);
        if (p == null || p.color != currentTurn) return false;

        List<Move> legal = getLegalMoves(r1, c1);
        boolean valid = false;
        for (Move m : legal) {
            if (m.toRow == r2 && m.toCol == c2) {
                valid = true;
                break;
            }
        }
        if (!valid) return false;

        applyMoveInternal(board, r1, c1, r2, c2);
        currentTurn = (currentTurn == PieceColor.WHITE) ? PieceColor.BLACK : PieceColor.WHITE;

        if (isCheckmate(currentTurn)) {
            gameOver = true;
            String winner = (currentTurn == PieceColor.WHITE) ? "الأسود" : "الأبيض";
            statusText = "كش ملك! فاز " + winner;
        } else if (isStalemate(currentTurn)) {
            gameOver = true;
            statusText = "تعادل (حصار)!";
        } else if (isInCheck(board, currentTurn)) {
            statusText = (currentTurn == PieceColor.WHITE) ? "كش! دور الأبيض" : "كش! دور الأسود";
        } else {
            statusText = (currentTurn == PieceColor.WHITE) ? "دور الأبيض" : "دور الأسود";
        }
        return true;
    }

    private void applyMoveInternal(Piece[][] b, int r1, int c1, int r2, int c2) {
        Piece moving = b[r1][c1];
        b[r2][c2] = moving;
        b[r1][c1] = null;

        // ترقية الجندي عند الوصول للنهاية
        if (moving.type == PieceType.PAWN) {
            if ((moving.color == PieceColor.WHITE && r2 == 0) ||
                (moving.color == PieceColor.BLACK && r2 == 7)) {
                moving.type = PieceType.QUEEN;
            }
        }
    }

    public List<Move> getLegalMoves(int row, int col) {
        List<Move> legal = new ArrayList<Move>();
        Piece p = getPiece(row, col);
        if (p == null) return legal;

        List<Move> pseudo = getPseudoMoves(board, row, col);
        for (Move m : pseudo) {
            Piece[][] copy = copyBoard(board);
            applyMoveInternal(copy, m.fromRow, m.fromCol, m.toRow, m.toCol);
            if (!isInCheck(copy, p.color)) {
                legal.add(m);
            }
        }
        return legal;
    }

    private Piece[][] copyBoard(Piece[][] src) {
        Piece[][] dst = new Piece[8][8];
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (src[r][c] != null) dst[r][c] = src[r][c].copy();
            }
        }
        return dst;
    }

    public boolean isInCheck(PieceColor color) {
        return isInCheck(board, color);
    }

    private boolean isInCheck(Piece[][] b, PieceColor color) {
        int kingR = -1, kingC = -1;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (b[r][c] != null && b[r][c].type == PieceType.KING && b[r][c].color == color) {
                    kingR = r;
                    kingC = c;
                    break;
                }
            }
        }
        if (kingR == -1) return false;

        PieceColor enemy = (color == PieceColor.WHITE) ? PieceColor.BLACK : PieceColor.WHITE;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (b[r][c] != null && b[r][c].color == enemy) {
                    List<Move> enemyMoves = getPseudoMoves(b, r, c);
                    for (Move m : enemyMoves) {
                        if (m.toRow == kingR && m.toCol == kingC) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private boolean hasAnyLegalMove(PieceColor color) {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (board[r][c] != null && board[r][c].color == color) {
                    if (!getLegalMoves(r, c).isEmpty()) return true;
                }
            }
        }
        return false;
    }

    public boolean isCheckmate(PieceColor color) {
        return isInCheck(board, color) && !hasAnyLegalMove(color);
    }

    public boolean isStalemate(PieceColor color) {
        return !isInCheck(board, color) && !hasAnyLegalMove(color);
    }

    private List<Move> getPseudoMoves(Piece[][] b, int r, int c) {
        List<Move> moves = new ArrayList<Move>();
        Piece p = b[r][c];
        if (p == null) return moves;

        switch (p.type) {
            case PAWN:
                int dir = (p.color == PieceColor.WHITE) ? -1 : 1;
                int startRow = (p.color == PieceColor.WHITE) ? 6 : 1;
                if (inBounds(r + dir, c) && b[r + dir][c] == null) {
                    moves.add(new Move(r, c, r + dir, c));
                    if (r == startRow && inBounds(r + 2 * dir, c) && b[r + 2 * dir][c] == null) {
                        moves.add(new Move(r, c, r + 2 * dir, c));
                    }
                }
                int[] capCols = {c - 1, c + 1};
                for (int nc : capCols) {
                    if (inBounds(r + dir, nc) && b[r + dir][nc] != null && b[r + dir][nc].color != p.color) {
                        moves.add(new Move(r, c, r + dir, nc));
                    }
                }
                break;

            case ROOK:
                addSlidingMoves(b, r, c, p.color, moves, new int[][]{{1,0},{-1,0},{0,1},{0,-1}});
                break;

            case BISHOP:
                addSlidingMoves(b, r, c, p.color, moves, new int[][]{{1,1},{1,-1},{-1,1},{-1,-1}});
                break;

            case QUEEN:
                addSlidingMoves(b, r, c, p.color, moves, new int[][]{
                        {1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}
                });
                break;

            case KNIGHT:
                int[][] jumps = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
                for (int[] j : jumps) {
                    int nr = r + j[0], nc = c + j[1];
                    if (inBounds(nr, nc) && (b[nr][nc] == null || b[nr][nc].color != p.color)) {
                        moves.add(new Move(r, c, nr, nc));
                    }
                }
                break;

            case KING:
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (dr == 0 && dc == 0) continue;
                        int nr = r + dr, nc = c + dc;
                        if (inBounds(nr, nc) && (b[nr][nc] == null || b[nr][nc].color != p.color)) {
                            moves.add(new Move(r, c, nr, nc));
                        }
                    }
                }
                break;
        }
        return moves;
    }

    private void addSlidingMoves(Piece[][] b, int r, int c, PieceColor color, List<Move> moves, int[][] dirs) {
        for (int[] d : dirs) {
            int nr = r + d[0], nc = c + d[1];
            while (inBounds(nr, nc)) {
                if (b[nr][nc] == null) {
                    moves.add(new Move(r, c, nr, nc));
                } else {
                    if (b[nr][nc].color != color) {
                        moves.add(new Move(r, c, nr, nc));
                    }
                    break;
                }
                nr += d[0];
                nc += d[1];
            }
        }
    }

    private boolean inBounds(int r, int c) {
        return r >= 0 && r < 8 && c >= 0 && c < 8;
    }

    // ذكاء اصطناعي بسيط للعب الفردي
    public Move getBestAiMove(PieceColor aiColor) {
        List<Move> allMoves = new ArrayList<Move>();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (board[r][c] != null && board[r][c].color == aiColor) {
                    allMoves.addAll(getLegalMoves(r, c));
                }
            }
        }
        if (allMoves.isEmpty()) return null;

        Move best = null;
        int bestScore = Integer.MIN_VALUE;
        Random rnd = new Random();

        for (Move m : allMoves) {
            int score = rnd.nextInt(5);
            Piece target = board[m.toRow][m.toCol];
            if (target != null) {
                score += getPieceValue(target.type) * 10;
            }
            // تشجيع السيطرة على الوسط
            if (m.toRow >= 2 && m.toRow <= 5 && m.toCol >= 2 && m.toCol <= 5) {
                score += 4;
            }
            if (score > bestScore) {
                bestScore = score;
                best = m;
            }
        }
        return best;
    }

    private int getPieceValue(PieceType t) {
        switch (t) {
            case PAWN: return 1;
            case KNIGHT: return 3;
            case BISHOP: return 3;
            case ROOK: return 5;
            case QUEEN: return 9;
            case KING: return 100;
        }
        return 0;
    }
}
