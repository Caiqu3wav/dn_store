'use client';

import { Suspense, useState } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import { ArrowLeft, Loader2, Lock } from 'lucide-react';
import { authService } from '@/services/authService';
import { getApiErrorMessage } from '@/utils/apiError';

const inputClassName =
    'h-12 w-full rounded-xl border border-gray-300 bg-white pl-11 pr-4 text-base text-[#111111] outline-none transition placeholder:text-gray-500 focus:border-brand-red-primary focus:ring-2 focus:ring-brand-red-primary disabled:cursor-not-allowed disabled:bg-gray-50 disabled:text-gray-600';
const inputIconClassName =
    'pointer-events-none absolute left-3.5 top-1/2 h-5 w-5 -translate-y-1/2 text-gray-500';

function ResetPasswordForm() {
    const router = useRouter();
    const searchParams = useSearchParams();
    const token = searchParams.get('token') || '';

    const [password, setPassword] = useState('');
    const [confirmPassword, setConfirmPassword] = useState('');
    const [error, setError] = useState(token ? '' : 'Este link de redefinição é inválido. Solicite um novo link.');
    const [isLoading, setIsLoading] = useState(false);
    const [isComplete, setIsComplete] = useState(false);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        if (!token) {
            setError('Este link de redefinição é inválido. Solicite um novo link.');
            return;
        }
        if (password !== confirmPassword) {
            setError('As senhas não coincidem.');
            return;
        }
        if (password.length < 8 || !/[A-Za-z]/.test(password) || !/\d/.test(password)) {
            setError('Use pelo menos 8 caracteres, incluindo uma letra e um número.');
            return;
        }

        setIsLoading(true);
        try {
            await authService.resetPassword({ token, newPassword: password });
            setIsComplete(true);
        } catch (err: unknown) {
            setError(getApiErrorMessage(err, 'Não foi possível redefinir a senha agora. Tente novamente.', {
                // O backend usa 400 para link inválido, expirado ou já utilizado.
                400: 'Este link é inválido, expirou ou já foi utilizado. Solicite uma nova redefinição.',
                429: 'Muitas tentativas. Aguarde alguns minutos e tente novamente.',
            }));
        } finally {
            setIsLoading(false);
        }
    };

    return (
        <div className="flex min-h-[calc(100vh-4.5rem)] items-center justify-center bg-white px-4 py-10 text-[#111111]">
            <div className="w-full max-w-md rounded-2xl border border-gray-200 bg-white p-8 shadow-lg shadow-black/5">
                <div className="mb-6 flex flex-col items-center text-center">
                    <div className="mb-5 flex h-14 w-14 items-center justify-center rounded-full bg-brand-red-primary/10">
                        <Lock className="h-7 w-7 text-brand-red-primary" aria-hidden="true" />
                    </div>

                    <h1 className="text-2xl font-bold text-[#111111]">Criar nova senha</h1>

                    <p aria-live="polite" className="mt-2 text-sm leading-relaxed text-gray-600">
                        {isComplete ? 'Sua senha foi atualizada. Agora você pode entrar com a nova senha.' : 'Crie uma senha segura para sua conta.'}
                    </p>
                </div>

                <form onSubmit={handleSubmit}>
                    <label htmlFor="reset-password" className="mb-2 block text-sm font-semibold text-[#111111]">
                        Nova senha
                    </label>

                    <div className="relative mb-4">
                        <Lock className={inputIconClassName} aria-hidden="true" />
                        <input
                            id="reset-password"
                            type="password"
                            placeholder="Digite sua nova senha"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            required
                            minLength={8}
                            maxLength={128}
                            disabled={isLoading || isComplete || !token}
                            className={inputClassName}
                        />
                    </div>

                    <label htmlFor="reset-confirm-password" className="mb-2 block text-sm font-semibold text-[#111111]">
                        Confirmar senha
                    </label>

                    <div className="relative">
                        <Lock className={inputIconClassName} aria-hidden="true" />
                        <input
                            id="reset-confirm-password"
                            type="password"
                            placeholder="Digite a senha novamente"
                            value={confirmPassword}
                            onChange={(e) => setConfirmPassword(e.target.value)}
                            required
                            minLength={8}
                            maxLength={128}
                            disabled={isLoading || isComplete || !token}
                            className={inputClassName}
                        />
                    </div>

                    {error && (
                        <p
                            role="alert"
                            className="mt-4 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
                        >
                            {error}
                        </p>
                    )}

                    <button
                        type="submit"
                        disabled={isLoading || !token}
                        className="mt-6 flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-brand-red-primary text-base font-semibold text-white transition focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-red-primary enabled:hover:bg-brand-secondary disabled:cursor-not-allowed disabled:opacity-70"
                    >
                        {isLoading && <Loader2 className="h-5 w-5 animate-spin" aria-hidden="true" />}
                        {isLoading ? 'Salvando...' : 'Redefinir senha'}
                    </button>
                </form>

                <button
                    type="button"
                    onClick={() => router.push('/auth')}
                    className="mt-6 flex w-full items-center justify-center gap-2 rounded-lg px-4 py-3 text-sm font-medium text-gray-600 transition hover:text-brand-red-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-red-primary"
                >
                    <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                    Voltar para o login
                </button>
            </div>
        </div>
    );
}

export default function ResetPasswordPage() {
    return (
        <Suspense fallback={<div className="min-h-screen" />}>
            <ResetPasswordForm />
        </Suspense>
    );
}
