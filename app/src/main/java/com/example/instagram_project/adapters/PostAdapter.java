package com.example.instagram_project.adapters;

import android.app.AlertDialog;
import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.instagram_project.R;
import com.example.instagram_project.models.Comment;
import com.example.instagram_project.models.Post;
import com.example.instagram_project.utils.FirebaseAuthHelper;
import com.example.instagram_project.utils.FirebaseFirestoreHelper;
import com.example.instagram_project.utils.SpamDetectionHelper;

import java.util.List;

public class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    private List<Post> posts;
    private Context context;
    private FirebaseAuthHelper authHelper;
    private FirebaseFirestoreHelper firestoreHelper;

    public PostAdapter(List<Post> posts, Context context, FirebaseAuthHelper authHelper, FirebaseFirestoreHelper firestoreHelper) {
        this.posts = posts;
        this.context = context;
        this.authHelper = authHelper;
        this.firestoreHelper = firestoreHelper;
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_post, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        Post post = posts.get(position);
        holder.bind(post);
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    class PostViewHolder extends RecyclerView.ViewHolder {
        private TextView tvUsername, tvCaption, tvLikesCount, tvCommentsCount, tvTimeAgo;
        private ImageView ivPostImage, ivLike, ivComment;
        private Button btnLike, btnComment;

        public PostViewHolder(@NonNull View itemView) {
            super(itemView);
            tvUsername = itemView.findViewById(R.id.tvUsername);
            tvCaption = itemView.findViewById(R.id.tvCaption);
            tvLikesCount = itemView.findViewById(R.id.tvLikesCount);
            tvCommentsCount = itemView.findViewById(R.id.tvCommentsCount);
            tvTimeAgo = itemView.findViewById(R.id.tvTimeAgo);
            ivPostImage = itemView.findViewById(R.id.ivPostImage);
            ivLike = itemView.findViewById(R.id.ivLike);
            ivComment = itemView.findViewById(R.id.ivComment);
            btnLike = itemView.findViewById(R.id.btnLike);
            btnComment = itemView.findViewById(R.id.btnComment);
        }

        public void bind(Post post) {
            tvUsername.setText(post.getUsername());
            tvCaption.setText(post.getCaption());
            tvLikesCount.setText(post.getLikesCount() + " likes");
            tvCommentsCount.setText(post.getCommentsCount() + " comments");
            
            // Set time ago
            if (post.getCreatedAt() != null) {
                CharSequence timeAgo = DateUtils.getRelativeTimeSpanString(
                    post.getCreatedAt().getTime(),
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS
                );
                tvTimeAgo.setText(timeAgo);
            }

            // Load post image
            if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
                Glide.with(context)
                    .load(post.getImageUrl())
                    .placeholder(R.drawable.ic_placeholder)
                    .into(ivPostImage);
            }

            // Check if current user liked this post
            String currentUserId = authHelper.getCurrentUser().getUid();
            firestoreHelper.checkIfUserLikedPost(post.getPostId(), currentUserId, new FirebaseFirestoreHelper.FirestoreDataCallback<Boolean>() {
                @Override
                public void onSuccess(Boolean isLiked) {
                    if (isLiked) {
                        ivLike.setImageResource(R.drawable.ic_like_filled);
                        btnLike.setText("Unlike");
                    } else {
                        ivLike.setImageResource(R.drawable.ic_like_empty);
                        btnLike.setText("Like");
                    }
                }

                @Override
                public void onFailure(String error) {
                    // Default to not liked
                    ivLike.setImageResource(R.drawable.ic_like_empty);
                    btnLike.setText("Like");
                }
            });

            // Set click listeners
            btnLike.setOnClickListener(v -> {
                String userId = authHelper.getCurrentUser().getUid();
                String username = authHelper.getCurrentUser().getEmail();
                
                firestoreHelper.checkIfUserLikedPost(post.getPostId(), userId, new FirebaseFirestoreHelper.FirestoreDataCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean isLiked) {
                        if (isLiked) {
                            // Unlike the post
                            firestoreHelper.unlikePost(post.getPostId(), userId, new FirebaseFirestoreHelper.FirestoreCallback() {
                                @Override
                                public void onSuccess() {
                                    Toast.makeText(context, "Post unliked", Toast.LENGTH_SHORT).show();
                                    // Update UI
                                    ivLike.setImageResource(R.drawable.ic_like_empty);
                                    btnLike.setText("Like");
                                    // Update likes count
                                    int currentLikes = post.getLikesCount();
                                    tvLikesCount.setText((currentLikes - 1) + " likes");
                                }

                                @Override
                                public void onFailure(String error) {
                                    Toast.makeText(context, "Failed to unlike post: " + error, Toast.LENGTH_SHORT).show();
                                }
                            });
                        } else {
                            // Like the post
                            firestoreHelper.likePost(post.getPostId(), userId, username, new FirebaseFirestoreHelper.FirestoreCallback() {
                                @Override
                                public void onSuccess() {
                                    Toast.makeText(context, "Post liked", Toast.LENGTH_SHORT).show();
                                    // Update UI
                                    ivLike.setImageResource(R.drawable.ic_like_filled);
                                    btnLike.setText("Unlike");
                                    // Update likes count
                                    int currentLikes = post.getLikesCount();
                                    tvLikesCount.setText((currentLikes + 1) + " likes");
                                }

                                @Override
                                public void onFailure(String error) {
                                    Toast.makeText(context, "Failed to like post: " + error, Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    }

                    @Override
                    public void onFailure(String error) {
                        Toast.makeText(context, "Error checking like status: " + error, Toast.LENGTH_SHORT).show();
                    }
                });
            });

            btnComment.setOnClickListener(v -> showCommentsDialog(post));
        }

        private void showCommentsDialog(Post post) {
            AlertDialog.Builder builder = new AlertDialog.Builder(context);
            builder.setTitle("Comments");

            // Create a layout for comments
            LinearLayout layout = new LinearLayout(context);
            layout.setOrientation(LinearLayout.VERTICAL);

            // Add existing comments
            if (post.getComments() != null && !post.getComments().isEmpty()) {
                for (Comment comment : post.getComments()) {
                    TextView commentView = new TextView(context);
                    commentView.setText(comment.getUsername() + ": " + comment.getText());
                    commentView.setPadding(16, 8, 16, 8);
                    layout.addView(commentView);
                }
            } else {
                TextView noCommentsView = new TextView(context);
                noCommentsView.setText("No comments yet");
                noCommentsView.setPadding(16, 8, 16, 8);
                layout.addView(noCommentsView);
            }

            // Add input field for new comment
            EditText etNewComment = new EditText(context);
            etNewComment.setHint("Add a comment...");
            layout.addView(etNewComment);

            builder.setView(layout);

            builder.setPositiveButton("Add Comment", (dialog, which) -> {
                String commentText = etNewComment.getText().toString().trim();
                if (!commentText.isEmpty()) {
                    String userId = authHelper.getCurrentUser().getUid();
                    String username = authHelper.getCurrentUser().getEmail();
                    
                    // Check for spam before adding comment
                    SpamDetectionHelper spamHelper = SpamDetectionHelper.getInstance();
                    if (!spamHelper.checkSpamAndRecordComment(userId, context)) {
                        // Spam detected - user will be logged out automatically
                        return;
                    }
                    
                    // Show remaining comments warning if close to limit
                    int remainingComments = 5 - spamHelper.getUserCommentCount(userId);
                    if (remainingComments <= 2 && remainingComments > 0) {
                        Toast.makeText(context, 
                            "⚠️ Warning: " + remainingComments + " comments remaining in 20 seconds", 
                            Toast.LENGTH_SHORT).show();
                    }
                    
                    firestoreHelper.addComment(post.getPostId(), userId, username, commentText, new FirebaseFirestoreHelper.FirestoreCallback() {
                        @Override
                        public void onSuccess() {
                            Toast.makeText(context, "Comment added", Toast.LENGTH_SHORT).show();
                            // Update comments count
                            int currentComments = post.getCommentsCount();
                            tvCommentsCount.setText((currentComments + 1) + " comments");
                        }

                        @Override
                        public void onFailure(String error) {
                            Toast.makeText(context, "Failed to add comment: " + error, Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });

            builder.setNegativeButton("Close", null);
            builder.show();
        }
    }
}
