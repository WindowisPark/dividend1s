import { create } from "zustand";
import api from "@/lib/api";
import type {
  ApiResponse,
  AuthData,
  LoginRequest,
  SignupRequest,
} from "@/types";

interface AuthState {
  token: string | null;
  userId: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (req: LoginRequest) => Promise<void>;
  signup: (req: SignupRequest) => Promise<void>;
  logout: () => void;
  hydrate: () => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  token: null,
  userId: null,
  isAuthenticated: false,
  isLoading: false,

  hydrate: () => {
    if (typeof window === "undefined") return;
    const token = localStorage.getItem("access_token");
    const userId = localStorage.getItem("user_id");
    if (token) {
      set({ token, userId, isAuthenticated: true });
    }
  },

  login: async (req) => {
    set({ isLoading: true });
    try {
      const { data } = await api.post<ApiResponse<AuthData>>(
        "/api/v1/auth/login",
        req
      );
      const authData = data.data!;
      localStorage.setItem("access_token", authData.access_token);
      if (authData.user_id) localStorage.setItem("user_id", authData.user_id);
      set({
        token: authData.access_token,
        userId: authData.user_id ?? null,
        isAuthenticated: true,
      });
    } finally {
      set({ isLoading: false });
    }
  },

  signup: async (req) => {
    set({ isLoading: true });
    try {
      const { data } = await api.post<ApiResponse<AuthData>>(
        "/api/v1/auth/signup",
        req
      );
      const authData = data.data!;
      localStorage.setItem("access_token", authData.access_token);
      if (authData.user_id) localStorage.setItem("user_id", authData.user_id);
      set({
        token: authData.access_token,
        userId: authData.user_id ?? null,
        isAuthenticated: true,
      });
    } finally {
      set({ isLoading: false });
    }
  },

  logout: () => {
    localStorage.removeItem("access_token");
    localStorage.removeItem("user_id");
    set({ token: null, userId: null, isAuthenticated: false });
  },
}));
