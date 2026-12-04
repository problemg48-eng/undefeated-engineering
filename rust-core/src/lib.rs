//! COSMIC AI Toolkit native core primitives.
//!
//! This crate provides serializable capability, task, file metadata, and
//! workspace boundary types. It does not execute model generated commands and
//! does not yet expose JNI bindings.

#![deny(unsafe_code)]

use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use thiserror::Error;
use uuid::Uuid;

/// Errors returned by native core operations.
#[derive(Debug, Error)]
pub enum CosmicError {
    /// An input did not pass validation.
    #[error("invalid input: {0}")]
    InvalidInput(String),
    /// The requested path escapes its workspace.
    #[error("workspace path is outside the approved root")]
    WorkspaceViolation,
    /// The filesystem operation failed.
    #[error("filesystem operation failed: {0}")]
    Io(#[from] std::io::Error),
}

/// Result type used by native core operations.
pub type CosmicResult<T> = Result<T, CosmicError>;

/// Native capabilities of a model. These do not imply external tools.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum ModelCapability {
    /// Text output.
    Text,
    /// Reasoning.
    Reasoning,
    /// Code generation.
    Coding,
    /// Native image generation.
    ImageGeneration,
    /// Native image editing.
    ImageEditing,
    /// Video generation.
    VideoGeneration,
    /// Video understanding.
    VideoUnderstanding,
    /// Audio input or output.
    Audio,
    /// Model tool calls.
    ToolCalling,
    /// Structured output.
    StructuredOutput,
    /// Image input.
    Vision,
}

/// External tool capabilities, distinct from model capabilities.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum ToolCapability {
    /// Image generation engine.
    ImageGeneration,
    /// Image editing engine.
    ImageEditing,
    /// Video generation engine.
    VideoGeneration,
    /// Video processing engine.
    VideoProcessing,
    /// Web search tool.
    WebSearch,
    /// Restricted file workspace tool.
    FileSystem,
    /// Isolated code execution tool.
    CodeExecution,
}

/// Model registry record.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CapabilityProfile {
    /// Provider identifier.
    pub provider_id: String,
    /// Model identifier.
    pub model_id: String,
    /// Native model capabilities.
    pub capabilities: Vec<ModelCapability>,
    /// Whether this provider model supports tool calling.
    pub supports_tool_calling: bool,
}

impl CapabilityProfile {
    /// Returns true only when the model itself has the capability.
    pub fn has_capability(&self, capability: &ModelCapability) -> bool {
        self.capabilities.contains(capability)
    }

    /// Checks orchestration prerequisites without treating a model as a tool.
    pub fn can_orchestrate(
        &self,
        required_tools: &[ToolCapability],
        available_tools: &[ToolCapability],
    ) -> bool {
        (required_tools.is_empty() || self.supports_tool_calling)
            && required_tools
                .iter()
                .all(|required| available_tools.contains(required))
    }
}

/// A task record. It is a state record, not an arbitrary command runner.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TaskRecord {
    /// Persistent task identifier.
    pub id: String,
    /// User provided task description.
    pub description: String,
    /// Current lifecycle state.
    pub state: TaskState,
}

/// Native task lifecycle states.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum TaskState {
    /// Waiting for explicit approval.
    AwaitingApproval,
    /// Approved and ready for a registered executor.
    Approved,
    /// Finished by a registered executor.
    Completed,
    /// Failed with a safe message.
    Failed(String),
    /// Cancelled before execution.
    Cancelled,
}

/// Creates approval-gated task records; it never runs task content.
#[derive(Debug, Default)]
pub struct TaskManager;

impl TaskManager {
    /// Creates a task in the awaiting approval state.
    pub fn create(&self, description: &str) -> CosmicResult<TaskRecord> {
        let description = description.trim();
        if description.is_empty() {
            return Err(CosmicError::InvalidInput(
                "task description is required".into(),
            ));
        }
        Ok(TaskRecord {
            id: Uuid::new_v4().to_string(),
            description: description.to_owned(),
            state: TaskState::AwaitingApproval,
        })
    }

    /// Marks a task approved. The caller must still hand it to a registered executor.
    pub fn approve(&self, task: &mut TaskRecord) -> CosmicResult<()> {
        if task.state != TaskState::AwaitingApproval {
            return Err(CosmicError::InvalidInput(
                "only pending tasks can be approved".into(),
            ));
        }
        task.state = TaskState::Approved;
        Ok(())
    }
}

/// File metadata report. It does not execute or extract file contents.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FileAnalysisReport {
    /// Display name supplied by the caller.
    pub name: String,
    /// Byte length.
    pub size_bytes: usize,
    /// BLAKE3 digest.
    pub blake3: String,
    /// Coarse extension based classification.
    pub detected_type: String,
}

/// Metadata only file analyzer.
pub struct FileProcessor;

impl FileProcessor {
    /// Analyzes a byte buffer without unpacking or executing it.
    pub fn analyze(name: &str, data: &[u8]) -> CosmicResult<FileAnalysisReport> {
        if name.trim().is_empty() {
            return Err(CosmicError::InvalidInput("file name is required".into()));
        }
        let extension = Path::new(name)
            .extension()
            .and_then(|value| value.to_str())
            .unwrap_or("")
            .to_ascii_lowercase();
        let detected_type = match extension.as_str() {
            "png" => "PNG image",
            "jpg" | "jpeg" => "JPEG image",
            "mp4" => "MP4 video",
            "pdf" => "PDF document",
            "apk" => "Android package",
            "zip" => "ZIP archive",
            "py" => "Python source",
            "rs" => "Rust source",
            "kt" => "Kotlin source",
            _ => "Unknown file type",
        };
        Ok(FileAnalysisReport {
            name: name.to_owned(),
            size_bytes: data.len(),
            blake3: blake3::hash(data).to_hex().to_string(),
            detected_type: detected_type.to_owned(),
        })
    }
}

/// Workspace rooted under one canonical directory.
pub struct WorkspaceManager {
    root: PathBuf,
}

impl WorkspaceManager {
    /// Creates or opens an app-owned workspace root.
    pub fn new(root: PathBuf) -> CosmicResult<Self> {
        std::fs::create_dir_all(&root)?;
        let root = std::fs::canonicalize(root)?;
        Ok(Self { root })
    }

    /// Resolves a relative workspace path and rejects traversal and symlink escape.
    pub fn resolve(&self, relative: &Path) -> CosmicResult<PathBuf> {
        if relative.is_absolute()
            || relative.components().any(|part| {
                matches!(
                    part,
                    std::path::Component::ParentDir
                        | std::path::Component::RootDir
                        | std::path::Component::Prefix(_)
                )
            })
        {
            return Err(CosmicError::WorkspaceViolation);
        }
        let candidate = self.root.join(relative);
        if candidate.exists() {
            let canonical_candidate = std::fs::canonicalize(&candidate)?;
            if !canonical_candidate.starts_with(&self.root) {
                return Err(CosmicError::WorkspaceViolation);
            }
            return Ok(canonical_candidate);
        }
        let existing = candidate.parent().unwrap_or(&self.root);
        let canonical_parent = std::fs::canonicalize(existing)?;
        if !canonical_parent.starts_with(&self.root) {
            return Err(CosmicError::WorkspaceViolation);
        }
        Ok(candidate)
    }

    /// Returns the canonical workspace root.
    pub fn root(&self) -> &Path {
        &self.root
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn image_capability_is_not_inferred_from_tooling() {
        let profile = CapabilityProfile {
            provider_id: "deepseek".into(),
            model_id: "coder".into(),
            capabilities: vec![ModelCapability::Coding],
            supports_tool_calling: true,
        };
        assert!(!profile.has_capability(&ModelCapability::ImageGeneration));
        assert!(profile.can_orchestrate(
            &[ToolCapability::ImageGeneration],
            &[ToolCapability::ImageGeneration]
        ));
        assert!(!profile.can_orchestrate(&[ToolCapability::ImageGeneration], &[]));
    }

    #[test]
    fn tasks_wait_for_approval() {
        let manager = TaskManager;
        let mut task = manager.create("inspect selected file").unwrap();
        assert_eq!(task.state, TaskState::AwaitingApproval);
        manager.approve(&mut task).unwrap();
        assert_eq!(task.state, TaskState::Approved);
    }

    #[test]
    fn file_analysis_returns_metadata() {
        let report = FileProcessor::analyze("picture.png", b"pixels").unwrap();
        assert_eq!(report.detected_type, "PNG image");
        assert_eq!(report.size_bytes, 6);
        assert_eq!(report.blake3, blake3::hash(b"pixels").to_hex().to_string());
    }

    #[test]
    fn workspace_blocks_parent_traversal() {
        let temp = tempfile::tempdir().unwrap();
        let workspace = WorkspaceManager::new(temp.path().join("workspace")).unwrap();
        assert!(workspace.resolve(Path::new("asset.png")).is_ok());
        assert!(matches!(
            workspace.resolve(Path::new("../outside")),
            Err(CosmicError::WorkspaceViolation)
        ));
    }

    #[cfg(unix)]
    #[test]
    fn workspace_blocks_symlink_escape() {
        let temp = tempfile::tempdir().unwrap();
        let root = temp.path().join("workspace");
        let outside = temp.path().join("outside.txt");
        std::fs::create_dir_all(&root).unwrap();
        std::fs::write(&outside, "outside").unwrap();
        std::os::unix::fs::symlink(&outside, root.join("link.txt")).unwrap();
        let workspace = WorkspaceManager::new(root).unwrap();
        assert!(matches!(
            workspace.resolve(Path::new("link.txt")),
            Err(CosmicError::WorkspaceViolation)
        ));
    }
}
