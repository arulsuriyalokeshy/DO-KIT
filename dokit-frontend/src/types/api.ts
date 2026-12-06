export interface ApiResponse<T> {
  success: boolean;
  message?: string;
  data: T;
  error?: string;
  timestamp?: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface UserResponse {
  id: string;
  email: string;
  fullName: string;
  role: 'USER' | 'ADMIN';
  createdAt?: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user?: UserResponse;
}

export type DocumentStatus = 'UPLOADED' | 'PROCESSING' | 'COMPLETED' | 'FAILED';

export interface DocumentMetadata {
  id: string;
  userId: string;
  fileName: string;
  contentType: string;
  fileSize: number;
  status: DocumentStatus;
  pageCount: number;
  wordCount: number;
  characterCount: number;
  lineCount: number;
  paragraphCount: number;
  sentenceCount: number;
  readingTimeMinutes: number;
  topKeywords?: string;
  summary?: string;
  reportObjectKey?: string;
  extractedTextKey?: string;
  errorMessage?: string;
  retryCount: number;
  createdAt: string;
  updatedAt: string;
  processedAt?: string;
}

export interface DocumentHistory {
  id: string;
  documentId: string;
  status: string;
  message: string;
  createdAt: string;
}

export interface DocumentSummaryStats {
  totalDocuments: number;
  completedDocuments: number;
  processingDocuments: number;
  failedDocuments: number;
  totalWordsAnalyzed: number;
}

export interface NotificationItem {
  id: string;
  userId: string;
  title: string;
  message: string;
  type: 'SUCCESS' | 'FAILURE' | 'INFO';
  documentId?: string;
  isRead: boolean;
  createdAt: string;
}
