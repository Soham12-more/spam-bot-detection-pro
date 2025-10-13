package com.example.instagram_project;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.instagram_project.adapters.PostAdapter;
import com.example.instagram_project.models.Post;
import com.example.instagram_project.utils.FirebaseAuthHelper;
import com.example.instagram_project.utils.FirebaseFirestoreHelper;
import com.example.instagram_project.utils.SpamDetectionHelper;

import java.util.ArrayList;
import java.util.List;

public class HomeActivity extends AppCompatActivity {

    private RecyclerView recyclerViewPosts;
    private PostAdapter postAdapter;
    private List<Post> posts;
    private FirebaseAuthHelper authHelper;
    private FirebaseFirestoreHelper firestoreHelper;
    private Button btnLogout, btnCreatePost;
    private TextView tvWelcome;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        authHelper = new FirebaseAuthHelper(this);
        firestoreHelper = new FirebaseFirestoreHelper(this);

        if (!authHelper.isUserLoggedIn()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        initializeViews();
        setupRecyclerView();
        loadPosts();
        setupClickListeners();
    }

    private void initializeViews() {
        recyclerViewPosts = findViewById(R.id.recyclerViewPosts);
        btnLogout = findViewById(R.id.btnLogout);
        btnCreatePost = findViewById(R.id.btnCreatePost);
        tvWelcome = findViewById(R.id.tvWelcome);
        
        String welcomeText = "Welcome, " + authHelper.getCurrentUser().getEmail();
        tvWelcome.setText(welcomeText);
    }

    private void setupRecyclerView() {
        posts = new ArrayList<>();
        postAdapter = new PostAdapter(posts, this, authHelper, firestoreHelper);
        recyclerViewPosts.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewPosts.setAdapter(postAdapter);
    }

    private void loadPosts() {
        firestoreHelper.getAllPosts(new FirebaseFirestoreHelper.FirestoreListCallback<Post>() {
            @Override
            public void onSuccess(List<Post> postList) {
                posts.clear();
                posts.addAll(postList);
                postAdapter.notifyDataSetChanged();
            }

            @Override
            public void onFailure(String error) {
                Toast.makeText(HomeActivity.this, "Failed to load posts: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupClickListeners() {
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Clear spam history for this user before logout
                String userId = authHelper.getCurrentUser().getUid();
                SpamDetectionHelper.getInstance().clearUserHistory(userId);
                
                authHelper.logout();
                startActivity(new Intent(HomeActivity.this, MainActivity.class));
                finish();
            }
        });

        btnCreatePost.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCreatePostDialog();
            }
        });
    }

    private void showCreatePostDialog() {
        // Create a simple dialog for creating posts
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Create New Post");

        // Create input fields
        final EditText etCaption = new EditText(this);
        etCaption.setHint("Enter caption...");
        
        final EditText etImageUrl = new EditText(this);
        etImageUrl.setHint("Enter image URL (placeholder)");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.addView(etImageUrl);
        layout.addView(etCaption);

        builder.setView(layout);

        builder.setPositiveButton("Post", (dialog, which) -> {
            String caption = etCaption.getText().toString().trim();
            String imageUrl = etImageUrl.getText().toString().trim();
            
            if (imageUrl.isEmpty()) {
                imageUrl = "https://via.placeholder.com/400x400?text=Post+Image";
            }
            
            if (!caption.isEmpty()) {
                createPost(caption, imageUrl);
            } else {
                Toast.makeText(this, "Please enter a caption", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void createPost(String caption, String imageUrl) {
        String postId = firestoreHelper.generateDocumentId("posts");
        String userId = authHelper.getCurrentUser().getUid();
        String username = authHelper.getCurrentUser().getEmail(); // Using email as username for now
        
        Post post = new Post(postId, userId, username, imageUrl, caption);
        
        firestoreHelper.createPost(post, new FirebaseFirestoreHelper.FirestoreCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(HomeActivity.this, "Post created successfully!", Toast.LENGTH_SHORT).show();
                loadPosts(); // Refresh the posts list
            }

            @Override
            public void onFailure(String error) {
                Toast.makeText(HomeActivity.this, "Failed to create post: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
